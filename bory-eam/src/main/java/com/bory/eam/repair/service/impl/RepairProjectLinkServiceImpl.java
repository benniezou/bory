package com.bory.eam.repair.service.impl;

import java.util.Objects;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.common.port.ProjectLinkChangeRecorder;
import com.bory.common.port.ProjectRefQueryPort;
import com.bory.common.utils.SecurityUtils;
import com.bory.eam.repair.domain.AssetRepairRecord;
import com.bory.eam.repair.mapper.AssetRepairRecordMapper;
import com.bory.eam.repair.service.IRepairProjectLinkService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 维修工单项目关联实现（仅显式关联，PM-G79；矩阵/CAS/留痕见接口注释）。
 * <p>
 * 项目引用与留痕走 bory-common 端口，EAM 不直读 pm 的 Mapper/实体。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@Service
public class RepairProjectLinkServiceImpl implements IRepairProjectLinkService
{
    private static final String PROJECT_DRAFT = "DRAFT";

    private static final String PROJECT_ACTIVE = "ACTIVE";

    private static final String PROJECT_ON_HOLD = "ON_HOLD";

    private static final String PERMI_BIND = "eam:repair:project:bind";

    private static final String PERMI_REBIND = "eam:repair:project:rebind";

    private static final String PERMI_UNBIND = "eam:repair:project:unbind";

    private static final int REASON_MAX_LENGTH = 500;

    @Autowired
    private AssetRepairRecordMapper repairMapper;

    @Autowired
    private ProjectRefQueryPort projectRefQueryPort;

    @Autowired
    private ProjectLinkChangeRecorder linkChangeRecorder;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String changeProject(Long repairId, Long newProjectId, String changeReason, String approvalNo, String operator)
    {
        if (newProjectId == null)
        {
            throw new ServiceException("目标项目不能为空，清空关联请走 DELETE 端点");
        }
        requireReason(changeReason);
        AssetRepairRecord repair = requireRepair(repairId);
        Long oldProjectId = repair.getProjectId();
        if (Objects.equals(oldProjectId, newProjectId))
        {
            throw new ServiceException("维修工单已关联该项目，无需变更");
        }
        String changeType = oldProjectId == null
                ? ProjectLinkChangeRecorder.CHANGE_BIND
                : ProjectLinkChangeRecorder.CHANGE_REBIND;
        assertPermi(ProjectLinkChangeRecorder.CHANGE_BIND.equals(changeType) ? PERMI_BIND : PERMI_REBIND);
        ProjectRefQueryPort.ProjectRef ref = requireProjectRef(newProjectId);
        // 矩阵行②：ON_HOLD 仅例外授权；行③：ON_HOLD/CANCELLED/CLOSED 一律拒
        String status = ref.getStatus();
        if (PROJECT_ON_HOLD.equals(status)
                && !(ProjectLinkChangeRecorder.CHANGE_BIND.equals(changeType) && StringUtils.hasText(approvalNo)))
        {
            throw new ServiceException("项目【" + refLabel(ref) + "】已暂停（ON_HOLD），"
                    + (ProjectLinkChangeRecorder.CHANGE_BIND.equals(changeType) ? "补关联需例外授权审批单号" : "不允许改关联"));
        }
        if (!(PROJECT_DRAFT.equals(status) || PROJECT_ACTIVE.equals(status) || PROJECT_ON_HOLD.equals(status)))
        {
            throw new ServiceException("项目【" + refLabel(ref) + "】状态 " + status + "，不允许维修工单项目关联");
        }
        if (casUpdate(repairId, oldProjectId, newProjectId) == 0)
        {
            throw new ServiceException("维修工单项目关联已被并发变更，请刷新后重试");
        }
        record(repairId, repair.getRepairNo(), oldProjectId, newProjectId, changeType, changeReason,
                ProjectLinkChangeRecorder.SOURCE_MANUAL, approvalNo, operator);
        return changeType;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unbindProject(Long repairId, String changeReason, String operator)
    {
        requireReason(changeReason);
        AssetRepairRecord repair = requireRepair(repairId);
        Long oldProjectId = repair.getProjectId();
        if (oldProjectId == null)
        {
            throw new ServiceException("维修工单未关联项目，无需清空");
        }
        assertPermi(PERMI_UNBIND);
        ProjectRefQueryPort.ProjectRef ref = projectRefQueryPort.findById(oldProjectId);
        // 矩阵行④：DRAFT/ACTIVE 可清；悬空引用允许清理；其余拒
        if (ref != null && !(PROJECT_DRAFT.equals(ref.getStatus()) || PROJECT_ACTIVE.equals(ref.getStatus())))
        {
            throw new ServiceException("项目【" + refLabel(ref) + "】状态 " + ref.getStatus() + "，不允许清空关联");
        }
        if (casUpdate(repairId, oldProjectId, null) == 0)
        {
            throw new ServiceException("维修工单项目关联已被并发变更，请刷新后重试");
        }
        record(repairId, repair.getRepairNo(), oldProjectId, null,
                ProjectLinkChangeRecorder.CHANGE_UNBIND, changeReason,
                ProjectLinkChangeRecorder.SOURCE_MANUAL, null, operator);
    }

    /** CAS：UPDATE ... WHERE id=? AND project_id=原值，0 行即冲突 */
    private int casUpdate(Long repairId, Long expectedProjectId, Long newProjectId)
    {
        LambdaUpdateWrapper<AssetRepairRecord> wrapper = new LambdaUpdateWrapper<AssetRepairRecord>()
                .set(AssetRepairRecord::getProjectId, newProjectId)
                .eq(AssetRepairRecord::getId, repairId);
        if (expectedProjectId == null)
        {
            wrapper.isNull(AssetRepairRecord::getProjectId);
        }
        else
        {
            wrapper.eq(AssetRepairRecord::getProjectId, expectedProjectId);
        }
        return repairMapper.update(null, wrapper);
    }

    private void record(Long repairId, String repairNo, Long oldProjectId, Long newProjectId,
            String changeType, String reason, String source, String approvalNo, String operator)
    {
        linkChangeRecorder.record(new ProjectLinkChangeRecorder.LinkChange(
                ProjectLinkChangeRecorder.BIZ_EAM_REPAIR, repairId, repairNo, oldProjectId, newProjectId,
                changeType, reason, resolveOperatorId(), operator, source, approvalNo, null));
    }

    private AssetRepairRecord requireRepair(Long repairId)
    {
        if (repairId == null)
        {
            throw new ServiceException("维修工单ID不能为空");
        }
        AssetRepairRecord repair = repairMapper.selectById(repairId);
        if (repair == null)
        {
            throw new ServiceException("维修工单不存在");
        }
        return repair;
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
