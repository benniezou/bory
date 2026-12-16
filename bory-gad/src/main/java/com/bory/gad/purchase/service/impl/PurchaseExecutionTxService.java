package com.bory.gad.purchase.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.purchase.domain.PurchaseExecution;
import com.bory.gad.purchase.domain.PurchaseExecutionItem;
import com.bory.gad.purchase.domain.PurchaseTask;
import com.bory.gad.purchase.domain.PurchaseTaskItem;
import com.bory.gad.purchase.mapper.PurchaseExecutionItemMapper;
import com.bory.gad.purchase.mapper.PurchaseExecutionMapper;
import com.bory.gad.purchase.mapper.PurchaseTaskItemMapper;
import com.bory.gad.purchase.mapper.PurchaseTaskMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 采购执行写事务（GAD-02.1.5）。
 *
 * <p>确认动作在同一事务内完成：执行单 CAS → 请购明细 purchased_qty 裸 SQL 回写（带 company_id）
 * → 任务完成度重算 → 状态日志/审核留痕 → 幂等记录。红冲生成负数执行单，同样回写净量。
 */
@Service
public class PurchaseExecutionTxService {

    static final String BIZ = "GAD_PURCHASE_EXECUTION";

    private static final String LABEL = "采购执行单";

    private final PurchaseExecutionMapper executionMapper;

    private final PurchaseExecutionItemMapper itemMapper;

    private final PurchaseTaskMapper taskMapper;

    private final PurchaseTaskItemMapper taskItemMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public PurchaseExecutionTxService(PurchaseExecutionMapper executionMapper,
                                      PurchaseExecutionItemMapper itemMapper,
                                      PurchaseTaskMapper taskMapper,
                                      PurchaseTaskItemMapper taskItemMapper,
                                      AuditTrail auditTrail, IdempotencyGuard idempotencyGuard) {
        this.executionMapper = executionMapper;
        this.itemMapper = itemMapper;
        this.taskMapper = taskMapper;
        this.taskItemMapper = taskItemMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ------------------------------------------------------------ 事务入口

    @Transactional(rollbackFor = Exception.class)
    public Long create(PurchaseExecution execution, List<PurchaseExecutionItem> items,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        execution.setVersionNo(0);
        execution.setDelFlag("0");
        execution.setCreatedBy(operator.getOperatorId());
        execution.setCreatedAt(now);
        execution.setUpdatedBy(operator.getOperatorId());
        execution.setUpdatedAt(now);
        executionMapper.insert(execution);
        stampItems(execution, items, now);
        for (PurchaseExecutionItem item : items) {
            itemMapper.insert(item);
        }
        auditTrail.logStatus(execution.getCompanyId(), BIZ, execution.getId(), StatusLog.DIM_BUSINESS,
                null, execution.getStatus(), "CREATE", operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, execution.getId(),
                execution.getCompanyId(), operator.getOperatorId());
        return execution.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(PurchaseExecution patch, List<PurchaseExecutionItem> items,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = executionMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        itemMapper.delete(Wrappers.<PurchaseExecutionItem>lambdaQuery()
                .eq(PurchaseExecutionItem::getExecutionId, patch.getId()));
        stampItems(patch, items, LocalDateTime.now());
        for (PurchaseExecutionItem item : items) {
            itemMapper.insert(item);
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, patch.getId(),
                patch.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void submit(PurchaseExecution patch, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = executionMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        beginTaskExecution(patch.getCompanyId(), patch.getTaskId(), operator);
        auditTrail.logStatus(patch.getCompanyId(), BIZ, patch.getId(), StatusLog.DIM_BUSINESS,
                PurchaseExecution.STATUS_DRAFT, PurchaseExecution.STATUS_SUBMITTED,
                "SUBMIT", operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, patch.getId(),
                patch.getCompanyId(), operator.getOperatorId());
    }

    /** 确认：状态落定 + 净量回写请购明细 + 任务重算，一个事务。 */
    @Transactional(rollbackFor = Exception.class)
    public void confirm(PurchaseExecution current, PurchaseExecution patch,
                        List<PurchaseExecutionItem> items, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        int rows = executionMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        for (PurchaseExecutionItem item : items) {
            if (item.getTaskItemId() != null) {
                taskMapper.addRequestLinePurchasedQty(current.getCompanyId(),
                        item.getRequestLineId(), item.getPurchasedQty());
            }
        }
        recalcTask(current.getCompanyId(), current.getTaskId(), operator);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), PurchaseExecution.STATUS_CONFIRMED, "CONFIRM", operator, null);
        auditTrail.logReview(current.getCompanyId(), BIZ, current.getId(), current.getExecutionNo(),
                "CONFIRM", current.getStatus(), PurchaseExecution.STATUS_CONFIRMED, operator, null, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void returnBack(PurchaseExecution current, PurchaseExecution patch, String reason,
                           OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = executionMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        recalcTask(current.getCompanyId(), current.getTaskId(), operator);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), PurchaseExecution.STATUS_DRAFT, "RETURN", operator, reason);
        auditTrail.logReview(current.getCompanyId(), BIZ, current.getId(), current.getExecutionNo(),
                "REJECT", current.getStatus(), PurchaseExecution.STATUS_DRAFT, operator, reason, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(PurchaseExecution current, PurchaseExecution patch, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = executionMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        recalcTask(current.getCompanyId(), current.getTaskId(), operator);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), PurchaseExecution.STATUS_CANCELLED, "CANCEL", operator, reason);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    /** 红冲：原单转 REVERSED + 负数冲销单（直接生效）+ 净量回写 + 任务重算。 */
    @Transactional(rollbackFor = Exception.class)
    public Long reverse(PurchaseExecution original, PurchaseExecution originalPatch,
                        PurchaseExecution reversal, List<PurchaseExecutionItem> reversalItems,
                        String reason, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        int rows = executionMapper.updateById(originalPatch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        LocalDateTime now = LocalDateTime.now();
        reversal.setVersionNo(0);
        reversal.setDelFlag("0");
        reversal.setCreatedBy(operator.getOperatorId());
        reversal.setCreatedAt(now);
        reversal.setUpdatedBy(operator.getOperatorId());
        reversal.setUpdatedAt(now);
        executionMapper.insert(reversal);
        stampItems(reversal, reversalItems, now);
        for (PurchaseExecutionItem item : reversalItems) {
            itemMapper.insert(item);
            if (item.getTaskItemId() != null) {
                taskMapper.addRequestLinePurchasedQty(reversal.getCompanyId(),
                        item.getRequestLineId(), item.getPurchasedQty());
            }
        }
        recalcTask(original.getCompanyId(), original.getTaskId(), operator);
        auditTrail.logStatus(original.getCompanyId(), BIZ, original.getId(), StatusLog.DIM_BUSINESS,
                original.getStatus(), PurchaseExecution.STATUS_REVERSED, "REVERSE", operator, reason);
        auditTrail.logReview(original.getCompanyId(), BIZ, original.getId(), original.getExecutionNo(),
                "REVERSE", original.getStatus(), PurchaseExecution.STATUS_REVERSED, operator, reason, null);
        auditTrail.logStatus(reversal.getCompanyId(), BIZ, reversal.getId(), StatusLog.DIM_BUSINESS,
                null, PurchaseExecution.STATUS_CONFIRMED, "CREATE_REVERSAL", operator, reason);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, reversal.getId(),
                reversal.getCompanyId(), operator.getOperatorId());
        return reversal.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void linkOrder(PurchaseExecution current, PurchaseExecution patch, String poRefNo,
                          OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = executionMapper.updateById(patch);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getPoSyncStatus(), PurchaseExecution.PO_SYNCED, "LINK_ORDER", operator, poRefNo);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 任务重算

    /** 首次提交执行：ASSIGNED → IN_PROGRESS（条件更新，幂等）。 */
    private void beginTaskExecution(Long companyId, Long taskId, OperatorContext operator) {
        taskMapper.update(null, Wrappers.<PurchaseTask>lambdaUpdate()
                .set(PurchaseTask::getStatus, PurchaseTask.STATUS_IN_PROGRESS)
                .set(PurchaseTask::getUpdatedBy, operator.getOperatorId())
                .set(PurchaseTask::getUpdatedAt, LocalDateTime.now())
                .setSql("version_no = version_no + 1")
                .eq(PurchaseTask::getId, taskId)
                .eq(PurchaseTask::getCompanyId, companyId)
                .eq(PurchaseTask::getStatus, PurchaseTask.STATUS_ASSIGNED));
    }

    /**
     * 执行动作后的任务重算（02.5.3.2.2 矩阵）：
     * 全部行净执行 ≥ 分配 → COMPLETED + completed 印记；部分 → PARTIAL_COMPLETED；
     * 存在 SUBMITTED 执行单 → 结果确认轨 PENDING；确认完成后自动回到 NOT_CHECKED/CONFIRMED 不覆盖。
     */
    void recalcTask(Long companyId, Long taskId, OperatorContext operator) {
        PurchaseTask task = taskMapper.selectOne(Wrappers.<PurchaseTask>lambdaQuery()
                .eq(PurchaseTask::getId, taskId)
                .eq(PurchaseTask::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (task == null || PurchaseTask.STATUS_CLOSED.equals(task.getStatus())
                || PurchaseTask.STATUS_CANCELLED.equals(task.getStatus())
                || PurchaseTask.STATUS_DRAFT.equals(task.getStatus())) {
            return;
        }
        List<PurchaseTaskItem> lines = taskItemMapper.selectList(Wrappers.<PurchaseTaskItem>lambdaQuery()
                .eq(PurchaseTaskItem::getTaskId, taskId)
                .ne(PurchaseTaskItem::getLineStatus, PurchaseTaskItem.LINE_CANCELLED));
        Map<Long, BigDecimal> netByLine = new java.util.HashMap<>();
        for (Map<String, Object> row : executionMapper.selectNetExecutedByTask(companyId, taskId)) {
            Object key = row.get("taskItemId");
            if (key != null) {
                netByLine.put(((Number) key).longValue(), toDecimal(row.get("netQty")));
            }
        }
        boolean allComplete = !lines.isEmpty();
        boolean anyExecuted = false;
        for (PurchaseTaskItem line : lines) {
            BigDecimal net = netByLine.getOrDefault(line.getId(), BigDecimal.ZERO);
            if (net.compareTo(BigDecimal.ZERO) > 0) {
                anyExecuted = true;
            }
            if (net.compareTo(line.getAssignedQty() == null ? BigDecimal.ZERO : line.getAssignedQty()) < 0) {
                allComplete = false;
            }
        }
        boolean pendingSubmitted = executionMapper.countByTaskAndStatus(companyId, taskId,
                PurchaseExecution.STATUS_SUBMITTED) > 0;
        String targetStatus;
        if (allComplete) {
            targetStatus = PurchaseTask.STATUS_COMPLETED;
        } else if (anyExecuted) {
            targetStatus = PurchaseTask.STATUS_PARTIAL_COMPLETED;
        } else {
            targetStatus = PurchaseTask.STATUS_IN_PROGRESS;
        }
        String confirmStatus = task.getConfirmStatus();
        if (pendingSubmitted) {
            confirmStatus = PurchaseTask.CONFIRM_PENDING;
        } else if (PurchaseTask.CONFIRM_PENDING.equals(task.getConfirmStatus())) {
            confirmStatus = PurchaseTask.CONFIRM_NOT_CHECKED;
        } else if (allComplete && PurchaseTask.CONFIRM_NOT_CHECKED.equals(task.getConfirmStatus())) {
            // 全部完成但从未送确认：结果确认轨进入待确认
            confirmStatus = PurchaseTask.CONFIRM_PENDING;
        }
        LocalDateTime now = LocalDateTime.now();
        taskMapper.update(null, Wrappers.<PurchaseTask>lambdaUpdate()
                .set(PurchaseTask::getStatus, targetStatus)
                .set(PurchaseTask::getConfirmStatus, confirmStatus)
                .set(PurchaseTask::getCompletedBy,
                        PurchaseTask.STATUS_COMPLETED.equals(targetStatus) ? operator.getOperatorId() : null)
                .set(PurchaseTask::getCompletedAt,
                        PurchaseTask.STATUS_COMPLETED.equals(targetStatus) ? now : null)
                .set(PurchaseTask::getUpdatedBy, operator.getOperatorId())
                .set(PurchaseTask::getUpdatedAt, now)
                .setSql("version_no = version_no + 1")
                .eq(PurchaseTask::getId, taskId)
                .eq(PurchaseTask::getCompanyId, companyId)
                .eq(PurchaseTask::getVersionNo, task.getVersionNo()));
    }

    // ------------------------------------------------------------ helpers

    PurchaseExecution selectInCompany(Long companyId, Long id) {
        return executionMapper.selectOne(Wrappers.<PurchaseExecution>lambdaQuery()
                .eq(PurchaseExecution::getId, id)
                .eq(PurchaseExecution::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    List<PurchaseExecutionItem> selectItems(Long executionId) {
        return itemMapper.selectList(Wrappers.<PurchaseExecutionItem>lambdaQuery()
                .eq(PurchaseExecutionItem::getExecutionId, executionId)
                .orderByAsc(PurchaseExecutionItem::getId));
    }

    private void stampItems(PurchaseExecution execution, List<PurchaseExecutionItem> items,
                            LocalDateTime now) {
        for (PurchaseExecutionItem item : items) {
            item.setExecutionId(execution.getId());
            item.setCompanyId(execution.getCompanyId());
            item.setDelFlag("0");
            item.setCreatedAt(now);
        }
    }

    private static BigDecimal toDecimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal) {
            return (BigDecimal) value;
        }
        return new BigDecimal(value.toString());
    }
}
