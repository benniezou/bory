package com.bory.gad.purchase.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.purchase.domain.PurchaseTask;
import com.bory.gad.purchase.domain.PurchaseTaskAssignee;
import com.bory.gad.purchase.domain.PurchaseTaskChange;
import com.bory.gad.purchase.domain.PurchaseTaskItem;
import com.bory.gad.purchase.mapper.PurchaseTaskAssigneeMapper;
import com.bory.gad.purchase.mapper.PurchaseTaskChangeMapper;
import com.bory.gad.purchase.mapper.PurchaseTaskItemMapper;
import com.bory.gad.purchase.mapper.PurchaseTaskMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 采购任务写事务（GAD-02.1.4）。
 *
 * <p>顺序固定：主表 CAS → 明细/参与人/变更留痕 → 状态日志（DIM_BUSINESS + DIM_REVIEW 双轨）
 * → 审核留痕 → 幂等记录，同事务提交；失败整体回滚（幂等键可复用）。
 */
@Service
public class PurchaseTaskTxService {

    static final String BIZ = "GAD_PURCHASE_TASK";

    private static final String LABEL = "采购任务";

    private final PurchaseTaskMapper taskMapper;

    private final PurchaseTaskItemMapper itemMapper;

    private final PurchaseTaskAssigneeMapper assigneeMapper;

    private final PurchaseTaskChangeMapper changeMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public PurchaseTaskTxService(PurchaseTaskMapper taskMapper, PurchaseTaskItemMapper itemMapper,
                                 PurchaseTaskAssigneeMapper assigneeMapper,
                                 PurchaseTaskChangeMapper changeMapper,
                                 AuditTrail auditTrail, IdempotencyGuard idempotencyGuard) {
        this.taskMapper = taskMapper;
        this.itemMapper = itemMapper;
        this.assigneeMapper = assigneeMapper;
        this.changeMapper = changeMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ------------------------------------------------------------ 事务入口

    @Transactional(rollbackFor = Exception.class)
    public Long create(PurchaseTask task, List<PurchaseTaskItem> items,
                       List<PurchaseTaskAssignee> assignees, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        task.setVersionNo(0);
        task.setDelFlag("0");
        task.setCreatedBy(operator.getOperatorId());
        task.setCreatedAt(now);
        task.setUpdatedBy(operator.getOperatorId());
        task.setUpdatedAt(now);
        taskMapper.insert(task);
        stampItems(task, items, operator, now);
        for (PurchaseTaskItem item : items) {
            itemMapper.insert(item);
        }
        stampAssignees(task, assignees, now);
        for (PurchaseTaskAssignee assignee : assignees) {
            assigneeMapper.insert(assignee);
        }
        auditTrail.logStatus(task.getCompanyId(), BIZ, task.getId(), StatusLog.DIM_BUSINESS,
                null, task.getStatus(), "CREATE", operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, task.getId(),
                task.getCompanyId(), operator.getOperatorId());
        return task.getId();
    }

    /** 草稿编辑：主表 CAS + 明细整体替换 + 参与人整体替换。 */
    @Transactional(rollbackFor = Exception.class)
    public void updateDraft(PurchaseTask patch, List<PurchaseTaskItem> items,
                            List<PurchaseTaskAssignee> assignees, OperatorContext operator,
                            String idempotencyKey, String fingerprint) {
        int rows = taskMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        itemMapper.delete(Wrappers.<PurchaseTaskItem>lambdaQuery()
                .eq(PurchaseTaskItem::getTaskId, patch.getId()));
        LocalDateTime now = LocalDateTime.now();
        stampItems(patch, items, operator, now);
        for (PurchaseTaskItem item : items) {
            itemMapper.insert(item);
        }
        assigneeMapper.delete(Wrappers.<PurchaseTaskAssignee>lambdaQuery()
                .eq(PurchaseTaskAssignee::getTaskId, patch.getId()));
        stampAssignees(patch, assignees, now);
        for (PurchaseTaskAssignee assignee : assignees) {
            assigneeMapper.insert(assignee);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, patch.getId(),
                patch.getCompanyId(), operator.getOperatorId());
    }

    /** 动作流转统一入口：业务轨 + 复核轨日志在同一条语句级事务里落齐。 */
    @Transactional(rollbackFor = Exception.class)
    public void transition(PurchaseTask patch, String fromStatus, String actionCode,
                           String reviewFrom, String reviewTo, String reviewAction,
                           String changeType, String reason, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        doTransition(patch, fromStatus, actionCode, reviewFrom, reviewTo, reviewAction,
                changeType, reason, operator, idempotencyKey, fingerprint);
    }

    /** 分派/改派：参与人替换与主表流转同事务（避免两步各自提交的原子性缺口）。 */
    @Transactional(rollbackFor = Exception.class)
    public void transitionWithAssignees(PurchaseTask patch, List<PurchaseTaskAssignee> assignees,
                                        String fromStatus, String actionCode,
                                        String reviewFrom, String reviewTo, String reviewAction,
                                        String changeType, String reason, OperatorContext operator,
                                        String idempotencyKey, String fingerprint) {
        int rows = taskMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        assigneeMapper.delete(Wrappers.<PurchaseTaskAssignee>lambdaQuery()
                .eq(PurchaseTaskAssignee::getTaskId, patch.getId()));
        stampAssignees(patch, assignees, LocalDateTime.now());
        for (PurchaseTaskAssignee assignee : assignees) {
            assigneeMapper.insert(assignee);
        }
        doTransitionLogs(patch, fromStatus, actionCode, reviewFrom, reviewTo, reviewAction,
                changeType, reason, operator);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, patch.getId(),
                patch.getCompanyId(), operator.getOperatorId());
    }

    private void doTransition(PurchaseTask patch, String fromStatus, String actionCode,
                              String reviewFrom, String reviewTo, String reviewAction,
                              String changeType, String reason, OperatorContext operator,
                              String idempotencyKey, String fingerprint) {
        int rows = taskMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        doTransitionLogs(patch, fromStatus, actionCode, reviewFrom, reviewTo, reviewAction,
                changeType, reason, operator);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, patch.getId(),
                patch.getCompanyId(), operator.getOperatorId());
    }

    private void doTransitionLogs(PurchaseTask patch, String fromStatus, String actionCode,
                                  String reviewFrom, String reviewTo, String reviewAction,
                                  String changeType, String reason, OperatorContext operator) {
        auditTrail.logStatus(patch.getCompanyId(), BIZ, patch.getId(), StatusLog.DIM_BUSINESS,
                fromStatus, patch.getStatus(), actionCode, operator, reason);
        if (reviewTo != null) {
            auditTrail.logStatus(patch.getCompanyId(), BIZ, patch.getId(), StatusLog.DIM_REVIEW,
                    reviewFrom, reviewTo, reviewAction == null ? actionCode : reviewAction,
                    operator, reason);
            auditTrail.logReview(patch.getCompanyId(), BIZ, patch.getId(), patch.getTaskNo(),
                    reviewAction == null ? actionCode : reviewAction, reviewFrom, reviewTo,
                    operator, reason, changeType);
        }
    }

    private void stampItems(PurchaseTask task, List<PurchaseTaskItem> items,
                            OperatorContext operator, LocalDateTime now) {
        for (PurchaseTaskItem item : items) {
            item.setTaskId(task.getId());
            item.setCompanyId(task.getCompanyId());
            item.setDelFlag("0");
            item.setCreatedBy(operator.getOperatorId());
            item.setCreatedAt(now);
            item.setUpdatedBy(operator.getOperatorId());
            item.setUpdatedAt(now);
        }
    }

    private void stampAssignees(PurchaseTask task, List<PurchaseTaskAssignee> assignees,
                                LocalDateTime now) {
        for (PurchaseTaskAssignee assignee : assignees) {
            assignee.setTaskId(task.getId());
            assignee.setCompanyId(task.getCompanyId());
            assignee.setDelFlag("0");
            if (assignee.getAssignedAt() == null) {
                assignee.setAssignedAt(now);
            }
        }
    }

    /** 拒绝任务：状态 + 行取消 + 请购明细取消量回写 + 参与人撤销，一个事务。 */
    @Transactional(rollbackFor = Exception.class)
    public void decline(PurchaseTask patch, String fromStatus, String fromAccept,
                        List<PurchaseTaskItem> cancelLines,
                        String reason, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        int rows = taskMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        for (PurchaseTaskItem line : cancelLines) {
            PurchaseTaskItem linePatch = new PurchaseTaskItem();
            linePatch.setId(line.getId());
            linePatch.setLineStatus(PurchaseTaskItem.LINE_CANCELLED);
            linePatch.setCancelReason(reason);
            linePatch.setUpdatedBy(operator.getOperatorId());
            linePatch.setUpdatedAt(LocalDateTime.now());
            itemMapper.updateById(linePatch);
            taskMapper.addRequestLineCancelledQty(patch.getCompanyId(), line.getRequestLineId(),
                    line.getAssignedQty());
        }
        revokeAllAssignees(patch.getId(), operator);
        auditTrail.logStatus(patch.getCompanyId(), BIZ, patch.getId(), StatusLog.DIM_BUSINESS,
                fromStatus, PurchaseTask.STATUS_CANCELLED, "DECLINE", operator, reason);
        auditTrail.logStatus(patch.getCompanyId(), BIZ, patch.getId(), StatusLog.DIM_REVIEW,
                fromAccept, PurchaseTask.ACCEPT_REJECTED, "DECLINE", operator, reason);
        auditTrail.logReview(patch.getCompanyId(), BIZ, patch.getId(), patch.getTaskNo(),
                "DECLINE", fromAccept, PurchaseTask.ACCEPT_REJECTED, operator, reason, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, patch.getId(),
                patch.getCompanyId(), operator.getOperatorId());
    }

    /** 取消任务：与拒绝同构，但走业务轨 CANCEL（草稿/未受理任务亦可取消）。 */
    @Transactional(rollbackFor = Exception.class)
    public void cancelTask(PurchaseTask patch, String fromStatus, List<PurchaseTaskItem> cancelLines,
                           String reason, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        int rows = taskMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        for (PurchaseTaskItem line : cancelLines) {
            PurchaseTaskItem linePatch = new PurchaseTaskItem();
            linePatch.setId(line.getId());
            linePatch.setLineStatus(PurchaseTaskItem.LINE_CANCELLED);
            linePatch.setCancelReason(reason);
            linePatch.setUpdatedBy(operator.getOperatorId());
            linePatch.setUpdatedAt(LocalDateTime.now());
            itemMapper.updateById(linePatch);
            taskMapper.addRequestLineCancelledQty(patch.getCompanyId(), line.getRequestLineId(),
                    line.getAssignedQty());
        }
        revokeAllAssignees(patch.getId(), operator);
        auditTrail.logStatus(patch.getCompanyId(), BIZ, patch.getId(), StatusLog.DIM_BUSINESS,
                fromStatus, PurchaseTask.STATUS_CANCELLED, "CANCEL", operator, reason);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, patch.getId(),
                patch.getCompanyId(), operator.getOperatorId());
    }

    /** 部分改派数量：行量覆盖 + CHANGED + 变更留痕（动作端点即时生效通道）。 */
    @Transactional(rollbackFor = Exception.class)
    public void reassign(PurchaseTask patch, PurchaseTaskItem linePatch, PurchaseTaskChange change,
                         java.math.BigDecimal cancelDelta, OperatorContext operator,
                         String idempotencyKey, String fingerprint) {
        int rows = taskMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        itemMapper.updateById(linePatch);
        changeMapper.insert(change);
        if (cancelDelta != null && cancelDelta.compareTo(java.math.BigDecimal.ZERO) > 0) {
            taskMapper.addRequestLineCancelledQty(patch.getCompanyId(), linePatch.getRequestLineId(),
                    cancelDelta);
        }
        auditTrail.logStatus(patch.getCompanyId(), BIZ, patch.getId(), StatusLog.DIM_BUSINESS,
                null, patch.getStatus(), "REASSIGN", operator, change.getChangeReason());
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, patch.getId(),
                patch.getCompanyId(), operator.getOperatorId());
    }

    /** 变更申请入队（PENDING）：只写变更单与复核留痕，不动业务数据。 */
    @Transactional(rollbackFor = Exception.class)
    public Long createChange(PurchaseTask task, PurchaseTaskChange change, OperatorContext operator,
                             String idempotencyKey, String fingerprint) {
        changeMapper.insert(change);
        auditTrail.logReview(task.getCompanyId(), BIZ, task.getId(), task.getTaskNo(),
                "CHANGE_REQUEST", null, PurchaseTaskChange.REVIEW_PENDING, operator,
                change.getChangeReason(), change.getChangeType());
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, change.getId(),
                task.getCompanyId(), operator.getOperatorId());
        return change.getId();
    }

    /** 变更复核：APPROVED 仅落复核结论，业务生效仍需动作端点（矩阵冻结口径）。 */
    @Transactional(rollbackFor = Exception.class)
    public void reviewChange(PurchaseTask task, PurchaseTaskChange current, PurchaseTaskChange changePatch,
                             boolean approve, String opinion, OperatorContext operator,
                             String idempotencyKey, String fingerprint) {
        PurchaseTask touch = new PurchaseTask();
        touch.setId(task.getId());
        touch.setCompanyId(task.getCompanyId());
        touch.setVersionNo(task.getVersionNo());
        touch.setUpdatedBy(operator.getOperatorId());
        touch.setUpdatedAt(LocalDateTime.now());
        int rows = taskMapper.updateById(touch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        changeMapper.updateById(changePatch);
        String to = approve ? PurchaseTaskChange.REVIEW_APPROVED : PurchaseTaskChange.REVIEW_REJECTED;
        auditTrail.logStatus(task.getCompanyId(), BIZ, task.getId(), StatusLog.DIM_REVIEW,
                PurchaseTaskChange.REVIEW_PENDING, to, approve ? "REVIEW_APPROVE" : "REVIEW_REJECT",
                operator, opinion);
        auditTrail.logReview(task.getCompanyId(), BIZ, task.getId(), task.getTaskNo(),
                approve ? "REVIEW_APPROVE" : "REVIEW_REJECT", PurchaseTaskChange.REVIEW_PENDING, to,
                operator, opinion, current.getChangeType());
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, task.getId(),
                task.getCompanyId(), operator.getOperatorId());
    }

    /** 重开：显式清完成/关闭印记（MP updateById 忽略 null，需显式 set + 手工 CAS）。 */
    @Transactional(rollbackFor = Exception.class)
    public void reopen(PurchaseTask task, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = taskMapper.update(null, Wrappers.<PurchaseTask>lambdaUpdate()
                .set(PurchaseTask::getStatus, PurchaseTask.STATUS_IN_PROGRESS)
                .set(PurchaseTask::getClosedFlag, "0")
                .set(PurchaseTask::getCompletedBy, null)
                .set(PurchaseTask::getCompletedAt, null)
                .set(PurchaseTask::getConfirmStatus, PurchaseTask.CONFIRM_NOT_CHECKED)
                .set(PurchaseTask::getUpdatedBy, operator.getOperatorId())
                .set(PurchaseTask::getUpdatedAt, now)
                .set(PurchaseTask::getVersionNo, task.getVersionNo() + 1)
                .eq(PurchaseTask::getId, task.getId())
                .eq(PurchaseTask::getCompanyId, task.getCompanyId())
                .eq(PurchaseTask::getVersionNo, task.getVersionNo()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(task.getCompanyId(), BIZ, task.getId(), StatusLog.DIM_BUSINESS,
                task.getStatus(), PurchaseTask.STATUS_IN_PROGRESS, "REOPEN", operator, reason);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, task.getId(),
                task.getCompanyId(), operator.getOperatorId());
    }

    /** 草稿删除：主表逻辑删 + 明细/参与人清理。 */
    @Transactional(rollbackFor = Exception.class)
    public void removeDraft(PurchaseTask task, OperatorContext operator,
                            String idempotencyKey, String fingerprint) {
        int rows = taskMapper.deleteById(task.getId());
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        itemMapper.delete(Wrappers.<PurchaseTaskItem>lambdaQuery()
                .eq(PurchaseTaskItem::getTaskId, task.getId()));
        assigneeMapper.delete(Wrappers.<PurchaseTaskAssignee>lambdaQuery()
                .eq(PurchaseTaskAssignee::getTaskId, task.getId()));
        auditTrail.logStatus(task.getCompanyId(), BIZ, task.getId(), StatusLog.DIM_BUSINESS,
                task.getStatus(), "DELETED", "REMOVE", operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, task.getId(),
                task.getCompanyId(), operator.getOperatorId());
    }

    private void revokeAllAssignees(Long taskId, OperatorContext operator) {
        LocalDateTime now = LocalDateTime.now();
        List<PurchaseTaskAssignee> active = assigneeMapper.selectList(
                Wrappers.<PurchaseTaskAssignee>lambdaQuery()
                        .eq(PurchaseTaskAssignee::getTaskId, taskId)
                        .isNull(PurchaseTaskAssignee::getRevokedAt));
        for (PurchaseTaskAssignee assignee : active) {
            PurchaseTaskAssignee patch = new PurchaseTaskAssignee();
            patch.setId(assignee.getId());
            patch.setRevokedAt(now);
            assigneeMapper.updateById(patch);
        }
    }

    /** 归属校验：company_id 谓词必须出现在同一条语句。 */
    PurchaseTask selectInCompany(Long companyId, Long id) {
        return taskMapper.selectOne(Wrappers.<PurchaseTask>lambdaQuery()
                .eq(PurchaseTask::getId, id)
                .eq(PurchaseTask::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    List<PurchaseTaskItem> selectItems(Long taskId) {
        return itemMapper.selectList(Wrappers.<PurchaseTaskItem>lambdaQuery()
                .eq(PurchaseTaskItem::getTaskId, taskId)
                .orderByAsc(PurchaseTaskItem::getId));
    }
}
