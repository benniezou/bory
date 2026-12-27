package com.bory.qms.inspection.service.impl;

import java.util.Objects;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.common.port.ProductionOrderProjectRefPort;
import com.bory.common.port.ProjectLinkChangeRecorder;
import com.bory.common.port.ProjectRefQueryPort;
import com.bory.common.utils.SecurityUtils;
import com.bory.qms.inspection.domain.InspectionTask;
import com.bory.qms.inspection.mapper.InspectionTaskMapper;
import com.bory.qms.inspection.service.IInspectionTaskProjectLinkService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 检验任务项目关联实现（矩阵/权限/CAS/留痕收口，见接口注释）。
 * <p>
 * qm_inspection_task 无 version 列，并发控制即 project_id 等值 CAS；
 * 项目引用与留痕全部走 bory-common 端口，QMS 不直读 pm/mes 的 Mapper（P0-2 教训）。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@Service
public class InspectionTaskProjectLinkServiceImpl implements IInspectionTaskProjectLinkService
{
    private static final String PROJECT_ON_HOLD = "ON_HOLD";

    private static final String PERMI_BIND = "qms:task:project:bind";

    private static final String PERMI_REBIND = "qms:task:project:rebind";

    private static final String PERMI_UNBIND = "qms:task:project:unbind";

    private static final int REASON_MAX_LENGTH = 500;

    @Autowired
    private InspectionTaskMapper taskMapper;

    @Autowired
    private ProjectRefQueryPort projectRefQueryPort;

    @Autowired
    private ProductionOrderProjectRefPort productionOrderProjectRefPort;

    @Autowired
    private ProjectLinkChangeRecorder linkChangeRecorder;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String changeProject(Long taskId, Long newProjectId, String changeReason, String approvalNo, String operator)
    {
        if (newProjectId == null)
        {
            throw new ServiceException("目标项目不能为空，清空关联请走 DELETE 端点");
        }
        requireReason(changeReason);
        InspectionTask task = requireTask(taskId);
        Long oldProjectId = task.getProjectId();
        if (Objects.equals(oldProjectId, newProjectId))
        {
            throw new ServiceException("检验任务已关联该项目，无需变更");
        }
        String changeType = oldProjectId == null
                ? ProjectLinkChangeRecorder.CHANGE_BIND
                : ProjectLinkChangeRecorder.CHANGE_REBIND;
        assertPermi(ProjectLinkChangeRecorder.CHANGE_BIND.equals(changeType) ? PERMI_BIND : PERMI_REBIND);
        ProjectRefQueryPort.ProjectRef ref = requireProjectRef(newProjectId);
        assertProjectAllowsLink(ref, changeType, approvalNo, "检验任务项目关联");
        if (casUpdate(taskId, oldProjectId, newProjectId) == 0)
        {
            throw new ServiceException("检验任务项目关联已被并发变更，请刷新后重试");
        }
        record(taskId, task.getTaskNo(), oldProjectId, newProjectId, changeType, changeReason,
                ProjectLinkChangeRecorder.SOURCE_MANUAL, approvalNo, operator);
        return changeType;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unbindProject(Long taskId, String changeReason, String operator)
    {
        requireReason(changeReason);
        InspectionTask task = requireTask(taskId);
        Long oldProjectId = task.getProjectId();
        if (oldProjectId == null)
        {
            throw new ServiceException("检验任务未关联项目，无需清空");
        }
        assertPermi(PERMI_UNBIND);
        ProjectRefQueryPort.ProjectRef ref = projectRefQueryPort.findById(oldProjectId);
        // 悬空引用（项目已删）允许清理；ON_HOLD/CANCELLED/CLOSED 一律拒绝清空
        if (ref != null && !allowsUnbind(ref.getStatus()))
        {
            throw new ServiceException("项目【" + refLabel(ref) + "】状态 " + ref.getStatus() + "，不允许清空关联");
        }
        if (casUpdate(taskId, oldProjectId, null) == 0)
        {
            throw new ServiceException("检验任务项目关联已被并发变更，请刷新后重试");
        }
        record(taskId, task.getTaskNo(), oldProjectId, null,
                ProjectLinkChangeRecorder.CHANGE_UNBIND, changeReason,
                ProjectLinkChangeRecorder.SOURCE_MANUAL, null, operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String inheritFromProductionOrder(Long taskId, String changeReason, String operator)
    {
        requireReason(changeReason);
        InspectionTask task = requireTask(taskId);
        if (task.getProductionOrderId() == null)
        {
            throw new ServiceException("检验任务无上游生产工单（productionOrderId 为空），不支持继承；"
                    + "IQC 等来源只允许显式关联（PM-G67）");
        }
        assertPermi(PERMI_BIND);
        Long upstream = productionOrderProjectRefPort.findProjectIdByOrderId(task.getProductionOrderId());
        if (upstream == null)
        {
            throw new ServiceException("上游生产工单未关联项目，无可继承的关联键");
        }
        Long oldProjectId = task.getProjectId();
        if (Objects.equals(oldProjectId, upstream))
        {
            throw new ServiceException("检验任务已继承该上游项目关联，无需重复操作");
        }
        String changeType = oldProjectId == null
                ? ProjectLinkChangeRecorder.CHANGE_BIND
                : ProjectLinkChangeRecorder.CHANGE_REBIND;
        ProjectRefQueryPort.ProjectRef ref = requireProjectRef(upstream);
        assertProjectAllowsLink(ref, changeType, null, "继承上游项目关联");
        if (casUpdate(taskId, oldProjectId, upstream) == 0)
        {
            throw new ServiceException("检验任务项目关联已被并发变更，请刷新后重试");
        }
        record(taskId, task.getTaskNo(), oldProjectId, upstream, changeType,
                "显式继承上游生产工单项目关联：" + changeReason,
                ProjectLinkChangeRecorder.SOURCE_SYSTEM, null, operator);
        return changeType;
    }

    /** 准入矩阵（§4.3 行②③④）：BIND 时 ON_HOLD 需 approvalNo；REBIND 起 ON_HOLD 一律拒 */
    static void assertProjectAllowsLink(ProjectRefQueryPort.ProjectRef ref, String changeType,
            String approvalNo, String action)
    {
        String status = ref.getStatus();
        if ("DRAFT".equals(status) || "ACTIVE".equals(status))
        {
            return;
        }
        if (PROJECT_ON_HOLD.equals(status))
        {
            if (ProjectLinkChangeRecorder.CHANGE_BIND.equals(changeType) && StringUtils.hasText(approvalNo))
            {
                return;
            }
            throw new ServiceException("项目【" + refLabel(ref) + "】已暂停（ON_HOLD），" + action
                    + "需例外授权审批单号且仅限补关联");
        }
        throw new ServiceException("项目【" + refLabel(ref) + "】状态 " + status + "，不允许" + action);
    }

    /** 清空矩阵（行④）：DRAFT/ACTIVE 可，其余拒 */
    static boolean allowsUnbind(String status)
    {
        return "DRAFT".equals(status) || "ACTIVE".equals(status);
    }

    /** CAS：UPDATE ... WHERE id=? AND project_id=原值，0 行即冲突 */
    private int casUpdate(Long taskId, Long expectedProjectId, Long newProjectId)
    {
        LambdaUpdateWrapper<InspectionTask> wrapper = new LambdaUpdateWrapper<InspectionTask>()
                .set(InspectionTask::getProjectId, newProjectId)
                .eq(InspectionTask::getId, taskId);
        if (expectedProjectId == null)
        {
            wrapper.isNull(InspectionTask::getProjectId);
        }
        else
        {
            wrapper.eq(InspectionTask::getProjectId, expectedProjectId);
        }
        return taskMapper.update(null, wrapper);
    }

    private void record(Long taskId, String taskNo, Long oldProjectId, Long newProjectId,
            String changeType, String reason, String source, String approvalNo, String operator)
    {
        linkChangeRecorder.record(new ProjectLinkChangeRecorder.LinkChange(
                ProjectLinkChangeRecorder.BIZ_QMS_TASK, taskId, taskNo, oldProjectId, newProjectId,
                changeType, reason, resolveOperatorId(), operator, source, approvalNo, null));
    }

    private InspectionTask requireTask(Long taskId)
    {
        if (taskId == null)
        {
            throw new ServiceException("检验任务ID不能为空");
        }
        InspectionTask task = taskMapper.selectById(taskId);
        if (task == null)
        {
            throw new ServiceException("检验任务不存在");
        }
        return task;
    }

    private ProjectRefQueryPort.ProjectRef requireProjectRef(Long projectId)
    {
        ProjectRefQueryPort.ProjectRef ref = projectRefQueryPort.findById(projectId);
        if (ref == null)
        {
            throw new ServiceException("项目不存在或已删除（关联异常展示，不自动修复）");
        }
        return ref;
    }

    private static String refLabel(ProjectRefQueryPort.ProjectRef ref)
    {
        return StringUtils.hasText(ref.getProjectNo()) ? ref.getProjectNo() : String.valueOf(ref.getId());
    }

    private static void requireReason(String reason)
    {
        if (!StringUtils.hasText(reason))
        {
            throw new ServiceException("项目关联变更原因必填");
        }
        if (reason.length() > REASON_MAX_LENGTH)
        {
            throw new ServiceException("变更原因超长（最多 " + REASON_MAX_LENGTH + " 字符）");
        }
    }

    private static void assertPermi(String permi)
    {
        boolean allowed;
        try
        {
            allowed = SecurityUtils.hasPermi(permi);
        }
        catch (Exception e)
        {
            allowed = true;
        }
        if (!allowed)
        {
            throw new ServiceException("缺少权限：" + permi);
        }
    }

    private static Long resolveOperatorId()
    {
        try
        {
            return SecurityUtils.getUserId();
        }
        catch (Exception e)
        {
            return 0L;
        }
    }
}
