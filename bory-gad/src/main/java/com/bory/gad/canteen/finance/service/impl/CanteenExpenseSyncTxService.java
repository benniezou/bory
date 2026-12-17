package com.bory.gad.canteen.finance.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.service.ICanteenBusinessHistoryService;
import com.bory.gad.canteen.finance.constants.CanteenFinanceConstants;
import com.bory.gad.canteen.finance.domain.CanteenExpense;
import com.bory.gad.canteen.finance.domain.CanteenExpenseSyncLog;
import com.bory.gad.canteen.finance.mapper.CanteenExpenseMapper;
import com.bory.gad.canteen.finance.mapper.CanteenExpenseSyncLogMapper;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

/**
 * 餐厅费用归集交接写事务（gad_canteen_expense_sync_log 联动 gad_canteen_expense.gad10_collect_status）：
 * 交接记录 CAS + 费用归集状态 CAS + 费用业务历史（businessType=EXPENSE，businessId=expenseId）
 * + 状态审计（GAD_CANTEEN_EXPENSE）+ 幂等键同事务。
 *
 * <p>GAD-10 尚未实现：仅落交接协议数据与载荷快照，不调用 GAD-10、不生成财务凭证/付款。
 * 交接记录同一公司同 sync_key 唯一；失败/重试复用同一行（attempt_count 递增：
 * 首次 collect=1，每次复用/重试 +1），成功/失败回写刷新 last_attempt_at 与结果说明；
 * 冲销仅 SUCCESS→REVERSED 且费用 SYNCED→REVERSED，保留 gad10_expense_id/gad10_synced_at 作为追踪。
 */
@Service
public class CanteenExpenseSyncTxService {

    static final String BIZ_SYNC = CanteenFinanceConstants.BIZ_EXPENSE_SYNC;

    private static final String EXPENSE_BIZ = CanteenFinanceConstants.BIZ_EXPENSE;

    private static final String SYNC_LOG_LABEL = "餐厅费用归集交接记录";

    private static final String EXPENSE_LABEL = "餐厅日常费用";

    private static final int STATUS_REASON_MAX_LENGTH = CanteenFinanceConstants.STATUS_LOG_REASON_MAX_LEN;

    private final CanteenExpenseSyncLogMapper syncLogMapper;

    private final CanteenExpenseMapper expenseMapper;

    private final ICanteenBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public CanteenExpenseSyncTxService(CanteenExpenseSyncLogMapper syncLogMapper,
                                       CanteenExpenseMapper expenseMapper,
                                       ICanteenBusinessHistoryService businessHistoryService,
                                       AuditTrail auditTrail,
                                       IdempotencyGuard idempotencyGuard) {
        this.syncLogMapper = syncLogMapper;
        this.expenseMapper = expenseMapper;
        this.businessHistoryService = businessHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ------------------------------------------------------------ 首次发起归集：新建 PENDING 交接记录（attempt=1）

    @Transactional(rollbackFor = Exception.class)
    public Long collectNew(CanteenExpenseSyncLog log, CanteenExpense expense, String reason,
                           OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        log.setAttemptCount(1);
        log.setLastAttemptAt(now);
        log.setCreatedAt(now);
        log.setUpdatedAt(now);
        try {
            syncLogMapper.insert(log);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("费用归集交接记录已存在，请刷新后重试");
        }
        int expenseRows = expenseMapper.update(null, Wrappers.<CanteenExpense>lambdaUpdate()
                .set(CanteenExpense::getGad10CollectStatus, CanteenFinanceConstants.COLLECT_PENDING)
                .set(CanteenExpense::getUpdatedAt, now)
                .eq(CanteenExpense::getId, expense.getId())
                .eq(CanteenExpense::getCompanyId, expense.getCompanyId())
                .in(CanteenExpense::getStatus, CanteenFinanceConstants.SYNCABLE_EXPENSE_STATUSES)
                .in(CanteenExpense::getGad10CollectStatus,
                        CanteenFinanceConstants.COLLECT_RETRYABLE_STATUSES));
        OptimisticLockUtils.checkUpdated(expenseRows, EXPENSE_LABEL);
        CanteenExpense after = CanteenFinanceSupport.copyExpense(expense);
        after.setGad10CollectStatus(CanteenFinanceConstants.COLLECT_PENDING);
        after.setUpdatedAt(now);
        recordHistoryAndAudit(expense, after, CanteenFinanceConstants.COLLECT_PENDING,
                CanteenFinanceConstants.ACTION_SYNC_COLLECT, reason, operator);
        idempotencyGuard.record(BIZ_SYNC, idempotencyKey, fingerprint, log.getId(),
                log.getCompanyId(), operator.getOperatorId());
        return log.getId();
    }

    // ------------------------------------------------------------ 重新发起/复用：同一交接记录（attempt+1，刷新载荷快照）并重置 PENDING

    @Transactional(rollbackFor = Exception.class)
    public void reCollect(CanteenExpenseSyncLog log, CanteenExpense expense, String payloadSnapshot,
                          String reason, OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int nextAttempt = (log.getAttemptCount() == null ? 0 : log.getAttemptCount()) + 1;
        int logRows = syncLogMapper.update(null, Wrappers.<CanteenExpenseSyncLog>lambdaUpdate()
                .set(CanteenExpenseSyncLog::getSyncStatus, CanteenFinanceConstants.SYNC_STATUS_PENDING)
                .set(CanteenExpenseSyncLog::getAttemptCount, nextAttempt)
                .set(CanteenExpenseSyncLog::getLastAttemptAt, now)
                .set(CanteenExpenseSyncLog::getResultMessage, null)
                .set(CanteenExpenseSyncLog::getPayloadSnapshot, payloadSnapshot)
                .set(CanteenExpenseSyncLog::getUpdatedAt, now)
                .eq(CanteenExpenseSyncLog::getId, log.getId())
                .eq(CanteenExpenseSyncLog::getCompanyId, log.getCompanyId())
                .eq(CanteenExpenseSyncLog::getSyncStatus, log.getSyncStatus()));
        OptimisticLockUtils.checkUpdated(logRows, SYNC_LOG_LABEL);
        int expenseRows = expenseMapper.update(null, Wrappers.<CanteenExpense>lambdaUpdate()
                .set(CanteenExpense::getGad10CollectStatus, CanteenFinanceConstants.COLLECT_PENDING)
                .set(CanteenExpense::getUpdatedAt, now)
                .eq(CanteenExpense::getId, expense.getId())
                .eq(CanteenExpense::getCompanyId, expense.getCompanyId())
                .in(CanteenExpense::getStatus, CanteenFinanceConstants.SYNCABLE_EXPENSE_STATUSES)
                .in(CanteenExpense::getGad10CollectStatus,
                        CanteenFinanceConstants.COLLECT_RETRYABLE_STATUSES));
        OptimisticLockUtils.checkUpdated(expenseRows, EXPENSE_LABEL);
        CanteenExpense after = CanteenFinanceSupport.copyExpense(expense);
        after.setGad10CollectStatus(CanteenFinanceConstants.COLLECT_PENDING);
        after.setUpdatedAt(now);
        String defaultReason = CanteenFinanceConstants.DEFAULT_SYNC_RECOLLECT_REASON
                + "（第" + nextAttempt + "次）";
        String chosenReason = StringUtils.hasText(reason) ? reason : defaultReason;
        recordHistoryAndAudit(expense, after, CanteenFinanceConstants.COLLECT_PENDING,
                CanteenFinanceConstants.ACTION_SYNC_COLLECT,
                CanteenFinanceSupport.truncate(chosenReason, CanteenFinanceConstants.REASON_MAX_LEN),
                operator);
        idempotencyGuard.record(BIZ_SYNC, idempotencyKey, fingerprint, log.getId(),
                log.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 成功回写：交接 SUCCESS + 费用 SYNCED

    @Transactional(rollbackFor = Exception.class)
    public void markSuccess(CanteenExpenseSyncLog log, CanteenExpense expense, Long targetRecordId,
                            String resultMessage, OperatorContext operator,
                            String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        String message = CanteenFinanceSupport.defaultIfBlank(resultMessage,
                CanteenFinanceConstants.SYNC_SUCCESS_DEFAULT_MESSAGE,
                CanteenFinanceConstants.RESULT_MESSAGE_MAX_LEN);
        int logRows = syncLogMapper.update(null, Wrappers.<CanteenExpenseSyncLog>lambdaUpdate()
                .set(CanteenExpenseSyncLog::getSyncStatus, CanteenFinanceConstants.SYNC_STATUS_SUCCESS)
                .set(CanteenExpenseSyncLog::getTargetRecordId, targetRecordId)
                .set(CanteenExpenseSyncLog::getResultMessage, message)
                .set(CanteenExpenseSyncLog::getLastAttemptAt, now)
                .set(CanteenExpenseSyncLog::getUpdatedAt, now)
                .eq(CanteenExpenseSyncLog::getId, log.getId())
                .eq(CanteenExpenseSyncLog::getCompanyId, log.getCompanyId())
                .eq(CanteenExpenseSyncLog::getSyncStatus, log.getSyncStatus()));
        OptimisticLockUtils.checkUpdated(logRows, SYNC_LOG_LABEL);
        int expenseRows = expenseMapper.update(null, Wrappers.<CanteenExpense>lambdaUpdate()
                .set(CanteenExpense::getGad10CollectStatus, CanteenFinanceConstants.COLLECT_SYNCED)
                .set(CanteenExpense::getGad10ExpenseId, targetRecordId)
                .set(CanteenExpense::getGad10SyncedAt, now)
                .set(CanteenExpense::getUpdatedAt, now)
                .eq(CanteenExpense::getId, expense.getId())
                .eq(CanteenExpense::getCompanyId, expense.getCompanyId())
                .in(CanteenExpense::getStatus, CanteenFinanceConstants.SYNCABLE_EXPENSE_STATUSES)
                .in(CanteenExpense::getGad10CollectStatus,
                        CanteenFinanceConstants.COLLECT_RETRYABLE_STATUSES));
        OptimisticLockUtils.checkUpdated(expenseRows, EXPENSE_LABEL);
        CanteenExpense after = CanteenFinanceSupport.copyExpense(expense);
        after.setGad10CollectStatus(CanteenFinanceConstants.COLLECT_SYNCED);
        after.setGad10ExpenseId(targetRecordId);
        after.setGad10SyncedAt(now);
        after.setUpdatedAt(now);
        recordHistoryAndAudit(expense, after, CanteenFinanceConstants.COLLECT_SYNCED,
                CanteenFinanceConstants.ACTION_SYNC_SUCCESS, message, operator);
        idempotencyGuard.record(BIZ_SYNC, idempotencyKey, fingerprint, log.getId(),
                log.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 失败回写：交接 FAILED + 费用 FAILED（可重试）

    @Transactional(rollbackFor = Exception.class)
    public void markFailed(CanteenExpenseSyncLog log, CanteenExpense expense, String resultMessage,
                           OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int logRows = syncLogMapper.update(null, Wrappers.<CanteenExpenseSyncLog>lambdaUpdate()
                .set(CanteenExpenseSyncLog::getSyncStatus, CanteenFinanceConstants.SYNC_STATUS_FAILED)
                .set(CanteenExpenseSyncLog::getResultMessage, resultMessage)
                .set(CanteenExpenseSyncLog::getLastAttemptAt, now)
                .set(CanteenExpenseSyncLog::getUpdatedAt, now)
                .eq(CanteenExpenseSyncLog::getId, log.getId())
                .eq(CanteenExpenseSyncLog::getCompanyId, log.getCompanyId())
                .eq(CanteenExpenseSyncLog::getSyncStatus, log.getSyncStatus()));
        OptimisticLockUtils.checkUpdated(logRows, SYNC_LOG_LABEL);
        int expenseRows = expenseMapper.update(null, Wrappers.<CanteenExpense>lambdaUpdate()
                .set(CanteenExpense::getGad10CollectStatus, CanteenFinanceConstants.COLLECT_FAILED)
                .set(CanteenExpense::getUpdatedAt, now)
                .eq(CanteenExpense::getId, expense.getId())
                .eq(CanteenExpense::getCompanyId, expense.getCompanyId())
                .in(CanteenExpense::getStatus, CanteenFinanceConstants.SYNCABLE_EXPENSE_STATUSES)
                .in(CanteenExpense::getGad10CollectStatus,
                        CanteenFinanceConstants.COLLECT_RETRYABLE_STATUSES));
        OptimisticLockUtils.checkUpdated(expenseRows, EXPENSE_LABEL);
        CanteenExpense after = CanteenFinanceSupport.copyExpense(expense);
        after.setGad10CollectStatus(CanteenFinanceConstants.COLLECT_FAILED);
        after.setUpdatedAt(now);
        recordHistoryAndAudit(expense, after, CanteenFinanceConstants.COLLECT_FAILED,
                CanteenFinanceConstants.ACTION_SYNC_FAIL, resultMessage, operator);
        idempotencyGuard.record(BIZ_SYNC, idempotencyKey, fingerprint, log.getId(),
                log.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 冲销：仅 SUCCESS/SYNCED → REVERSED（保留 gad10_expense_id/gad10_synced_at 追踪）

    @Transactional(rollbackFor = Exception.class)
    public void reverse(CanteenExpenseSyncLog log, CanteenExpense expense, String reason,
                        OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        String message = CanteenFinanceSupport.truncate(CanteenFinanceConstants.SYNC_REVERSE_PREFIX + reason,
                CanteenFinanceConstants.RESULT_MESSAGE_MAX_LEN);
        int logRows = syncLogMapper.update(null, Wrappers.<CanteenExpenseSyncLog>lambdaUpdate()
                .set(CanteenExpenseSyncLog::getSyncStatus, CanteenFinanceConstants.SYNC_STATUS_REVERSED)
                .set(CanteenExpenseSyncLog::getResultMessage, message)
                .set(CanteenExpenseSyncLog::getUpdatedAt, now)
                .eq(CanteenExpenseSyncLog::getId, log.getId())
                .eq(CanteenExpenseSyncLog::getCompanyId, log.getCompanyId())
                .eq(CanteenExpenseSyncLog::getSyncStatus, CanteenFinanceConstants.SYNC_STATUS_SUCCESS));
        OptimisticLockUtils.checkUpdated(logRows, SYNC_LOG_LABEL);
        int expenseRows = expenseMapper.update(null, Wrappers.<CanteenExpense>lambdaUpdate()
                .set(CanteenExpense::getGad10CollectStatus, CanteenFinanceConstants.COLLECT_REVERSED)
                .set(CanteenExpense::getUpdatedAt, now)
                .eq(CanteenExpense::getId, expense.getId())
                .eq(CanteenExpense::getCompanyId, expense.getCompanyId())
                .in(CanteenExpense::getStatus, CanteenFinanceConstants.SYNCABLE_EXPENSE_STATUSES)
                .eq(CanteenExpense::getGad10CollectStatus, CanteenFinanceConstants.COLLECT_SYNCED));
        OptimisticLockUtils.checkUpdated(expenseRows, EXPENSE_LABEL);
        CanteenExpense after = CanteenFinanceSupport.copyExpense(expense);
        after.setGad10CollectStatus(CanteenFinanceConstants.COLLECT_REVERSED);
        after.setUpdatedAt(now);
        recordHistoryAndAudit(expense, after, CanteenFinanceConstants.COLLECT_REVERSED,
                CanteenFinanceConstants.ACTION_SYNC_REVERSE, reason, operator);
        idempotencyGuard.record(BIZ_SYNC, idempotencyKey, fingerprint, log.getId(),
                log.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 内部：留痕

    private void recordHistoryAndAudit(CanteenExpense before, CanteenExpense after, String targetCollectStatus,
                                       String action, String reason, OperatorContext operator) {
        businessHistoryService.record(before.getCompanyId(), CanteenBaseConstants.HISTORY_EXPENSE,
                before.getId(), CanteenBaseConstants.HISTORY_CHANGE_STATUS,
                CanteenFinanceSupport.expenseSnapshot(before), CanteenFinanceSupport.expenseSnapshot(after),
                CanteenFinanceSupport.truncate(reason, CanteenFinanceConstants.REASON_MAX_LEN),
                operator.getOperatorId());
        auditTrail.logStatus(before.getCompanyId(), EXPENSE_BIZ, before.getId(),
                StatusLog.DIM_BUSINESS, before.getGad10CollectStatus(), targetCollectStatus, action,
                operator, CanteenFinanceSupport.truncate(reason, STATUS_REASON_MAX_LENGTH));
    }
}
