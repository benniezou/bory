package com.bory.mes.production.service.impl;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Objects;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.common.port.ProjectLinkChangeRecorder;
import com.bory.common.port.ProjectRefQueryPort;
import com.bory.common.utils.SecurityUtils;
import com.bory.mes.production.domain.ProductionOrder;
import com.bory.mes.production.mapper.ProductionOrderMapper;
import com.bory.mes.production.service.IProductionOrderProjectLinkService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 生产工单项目关联实现（矩阵/权限/CAS/留痕收口，见接口注释）。
 * <p>
 * 建单守卫必须落在 {@code createMo} 主流程内（MRP 下推、排产补单等旁路都经此入口），
 * 不允许 SQL 旁路（R03/D01-b）。CAS 用 project_id 原值等值条件，0 行即冲突；
 * production_order 本身带乐观锁列，但项目关联变更只按 project_id CAS，不额外推进状态。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@Service
public class ProductionOrderProjectLinkServiceImpl implements IProductionOrderProjectLinkService
{
    /** PM 项目状态（ProjectConstants 实测 5 值，跨模块经端口只读，不 import bory-plm） */
    private static final String PROJECT_DRAFT = "DRAFT";

    private static final String PROJECT_ACTIVE = "ACTIVE";

    private static final String PROJECT_ON_HOLD = "ON_HOLD";

    /** 权限码（与菜单种子脚本一致，对齐各域既有 production:order:* 前缀惯例） */
    private static final String PERMI_BIND = "production:order:project:bind";

    private static final String PERMI_REBIND = "production:order:project:rebind";

    private static final String PERMI_UNBIND = "production:order:project:unbind";

    /** 变更原因长度上限（bus_project_link_change.change_reason VARCHAR(500)） */
    private static final int REASON_MAX_LENGTH = 500;

    /** 子树级联单次最多处理的工单数（防环/防失控深度兜底） */
    private static final int SUBTREE_NODE_LIMIT = 500;

    @Autowired
    private ProductionOrderMapper moMapper;

    @Autowired
    private ProjectRefQueryPort projectRefQueryPort;

    @Autowired
    private ProjectLinkChangeRecorder linkChangeRecorder;

    @Override
    public CreateLinkSeed prepareForCreate(ProductionOrder mo)
    {
        if (mo == null)
        {
            return null;
        }
        if (mo.getProjectId() != null)
        {
            ProjectRefQueryPort.ProjectRef ref = requireProjectRef(mo.getProjectId());
            // 矩阵行①：DRAFT/ACTIVE 可携；ON_HOLD 仅例外授权（approvalNo）；CANCELLED/CLOSED 拒
            assertProjectAllowsLink(ref, ProjectLinkChangeRecorder.CHANGE_BIND, mo.getProjectApprovalNo(),
                    "建单携带项目关联");
            return new CreateLinkSeed(ProjectLinkChangeRecorder.SOURCE_MANUAL,
                    mo.getProjectApprovalNo(), "建单携带项目关联");
        }
        if (mo.getParentOrderId() != null)
        {
            // PM-G65：MRP 下推按 BOM 树建子工单时继承父单 project_id（受控继承，非推断匹配）
            ProductionOrder parent = moMapper.selectById(mo.getParentOrderId());
            if (parent != null && parent.getProjectId() != null)
            {
                mo.setProjectId(parent.getProjectId());
                return new CreateLinkSeed(ProjectLinkChangeRecorder.SOURCE_SYSTEM, null,
                        "MRP 下推子工单继承父工单【" + parent.getMoNo() + "】项目关联");
            }
        }
        return null;
    }

    @Override
    public void recordCreateLink(ProductionOrder mo, CreateLinkSeed seed, String operator)
    {
        if (seed == null || mo == null || mo.getProjectId() == null)
        {
            return;
        }
        record(mo.getId(), mo.getMoNo(), null, mo.getProjectId(),
                ProjectLinkChangeRecorder.CHANGE_BIND, seed.getReason(),
                seed.getSource(), seed.getApprovalNo(), operator);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String changeProject(Long orderId, Long newProjectId, String changeReason, String approvalNo, String operator)
    {
        if (newProjectId == null)
        {
            throw new ServiceException("目标项目不能为空，清空关联请走 DELETE 端点");
        }
        requireReason(changeReason);
        ProductionOrder mo = requireOrder(orderId);
        Long oldProjectId = mo.getProjectId();
        if (Objects.equals(oldProjectId, newProjectId))
        {
            throw new ServiceException("工单已关联该项目，无需变更");
        }
        String changeType = oldProjectId == null
                ? ProjectLinkChangeRecorder.CHANGE_BIND
                : ProjectLinkChangeRecorder.CHANGE_REBIND;
        assertPermi(ProjectLinkChangeRecorder.CHANGE_BIND.equals(changeType) ? PERMI_BIND : PERMI_REBIND);
        ProjectRefQueryPort.ProjectRef ref = requireProjectRef(newProjectId);
        // 矩阵行②：ON_HOLD 仅例外授权（approvalNo）；行③：ON_HOLD/CANCELLED/CLOSED 一律拒
        assertProjectAllowsLink(ref, changeType, approvalNo,
                ProjectLinkChangeRecorder.CHANGE_BIND.equals(changeType) ? "后台补关联" : "改关联");
        if (casUpdateProject(orderId, oldProjectId, newProjectId) == 0)
        {
            throw new ServiceException("工单项目关联已被并发变更，请刷新后重试");
        }
        record(orderId, mo.getMoNo(), oldProjectId, newProjectId, changeType, changeReason,
                ProjectLinkChangeRecorder.SOURCE_MANUAL, approvalNo, operator);
        if (ProjectLinkChangeRecorder.CHANGE_REBIND.equals(changeType))
        {
            rebindSubtree(mo, oldProjectId, newProjectId, changeReason, approvalNo, operator);
        }
        return changeType;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unbindProject(Long orderId, String changeReason, String operator)
    {
        requireReason(changeReason);
        ProductionOrder mo = requireOrder(orderId);
        Long oldProjectId = mo.getProjectId();
        if (oldProjectId == null)
        {
            throw new ServiceException("工单未关联项目，无需清空");
        }
        assertPermi(PERMI_UNBIND);
        ProjectRefQueryPort.ProjectRef ref = projectRefQueryPort.findById(oldProjectId);
        // 矩阵行④：DRAFT/ACTIVE 可清（原因必填）；悬空引用允许清理；其余状态拒
        if (ref != null && !("DRAFT".equals(ref.getStatus()) || PROJECT_ACTIVE.equals(ref.getStatus())))
        {
            throw new ServiceException("项目【" + refLabel(ref) + "】状态 " + ref.getStatus() + "，不允许清空关联");
        }
        if (casUpdateProject(orderId, oldProjectId, null) == 0)
        {
            throw new ServiceException("工单项目关联已被并发变更，请刷新后重试");
        }
        record(orderId, mo.getMoNo(), oldProjectId, null,
                ProjectLinkChangeRecorder.CHANGE_UNBIND, changeReason,
                ProjectLinkChangeRecorder.SOURCE_MANUAL, null, operator);
    }

    /**
     * PM-G65 子树同批受控变更：按 parent_order_id 逐层下钻，凡当前仍挂在旧项目上的子工单
     * 各自 CAS + 各自留痕（source=SYSTEM、approval_no 同值）；挂在其它项目上的子单不动，
     * 父子不一致按「关联异常」由报表暴露，不自动修复（D06）。
     */
    private void rebindSubtree(ProductionOrder parent, Long oldProjectId, Long newProjectId,
            String changeReason, String approvalNo, String operator)
    {
        Deque<Long> queue = new ArrayDeque<>();
        queue.add(parent.getId());
        int visited = 0;
        while (!queue.isEmpty())
        {
            Long currentId = queue.poll();
            List<ProductionOrder> children = moMapper.selectList(new LambdaQueryWrapper<ProductionOrder>()
                    .eq(ProductionOrder::getParentOrderId, currentId));
            for (ProductionOrder child : children)
            {
                if (++visited > SUBTREE_NODE_LIMIT)
                {
                    throw new ServiceException("子工单树规模超限（" + SUBTREE_NODE_LIMIT + "），拒绝级联变更");
                }
                queue.add(child.getId());
                if (!Objects.equals(child.getProjectId(), oldProjectId))
                {
                    continue;
                }
                if (casUpdateProject(child.getId(), oldProjectId, newProjectId) == 0)
                {
                    throw new ServiceException("子工单【" + child.getMoNo() + "】项目关联已被并发变更，整批回滚");
                }
                record(child.getId(), child.getMoNo(), oldProjectId, newProjectId,
                        ProjectLinkChangeRecorder.CHANGE_REBIND,
                        "父工单【" + parent.getMoNo() + "】项目关联级联变更：" + changeReason,
                        ProjectLinkChangeRecorder.SOURCE_SYSTEM, approvalNo, operator);
            }
        }
    }

    /** CAS：UPDATE ... WHERE id=? AND project_id=原值（0 行即冲突）；@TableLogic 自动补 del_flag='0' */
    private int casUpdateProject(Long orderId, Long expectedProjectId, Long newProjectId)
    {
        LambdaUpdateWrapper<ProductionOrder> wrapper = new LambdaUpdateWrapper<ProductionOrder>()
                .set(ProductionOrder::getProjectId, newProjectId)
                .eq(ProductionOrder::getId, orderId);
        if (expectedProjectId == null)
        {
            wrapper.isNull(ProductionOrder::getProjectId);
        }
        else
        {
            wrapper.eq(ProductionOrder::getProjectId, expectedProjectId);
        }
        return moMapper.update(null, wrapper);
    }

    private void record(Long orderId, String moNo, Long oldProjectId, Long newProjectId,
            String changeType, String reason, String source, String approvalNo, String operator)
    {
        linkChangeRecorder.record(new ProjectLinkChangeRecorder.LinkChange(
                ProjectLinkChangeRecorder.BIZ_MES_ORDER, orderId, moNo, oldProjectId, newProjectId,
                changeType, reason, resolveOperatorId(), operator, source, approvalNo, null));
    }

    private ProductionOrder requireOrder(Long orderId)
    {
        if (orderId == null)
        {
            throw new ServiceException("生产工单ID不能为空");
        }
        ProductionOrder mo = moMapper.selectById(orderId);
        if (mo == null)
        {
            throw new ServiceException("生产工单不存在或已删除");
        }
        return mo;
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

    /**
     * 准入矩阵守卫（pm-spec §4.3 行①②③）：DRAFT/ACTIVE 放行；
     * ON_HOLD 仅 BIND（建单携带/后台补关联）且例外授权审批单号齐备时放行；
     * REBIND 起 ON_HOLD 拒绝；CANCELLED/CLOSED 一律拒绝。
     */
    private void assertProjectAllowsLink(ProjectRefQueryPort.ProjectRef ref, String changeType,
            String approvalNo, String action)
    {
        String status = ref.getStatus();
        if (PROJECT_DRAFT.equals(status) || PROJECT_ACTIVE.equals(status))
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
                    + "需例外授权审批单号且仅限补关联/建单携带");
        }
        throw new ServiceException("项目【" + refLabel(ref) + "】状态 " + status + "，不允许" + action);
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

    /** 登录态下按细粒度权限码二次收口；无登录上下文（系统内部链路/单测）由 Controller 入口守卫兜底 */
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
