package com.bory.gad.meeting.minutes.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.meeting.minutes.constants.MeetingMinutesConstants;
import com.bory.gad.meeting.minutes.domain.MeetingExpense;
import com.bory.gad.meeting.minutes.domain.MeetingExpenseSyncLog;
import com.bory.gad.meeting.minutes.mapper.MeetingExpenseMapper;
import com.bory.gad.meeting.minutes.mapper.MeetingExpenseSyncLogMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 会议费用归集交接写事务（gad_meeting_expense_sync_log 联动 gad_meeting_expense.gad10_collect_status，05.7 #8）：
 * 交接记录 CAS + 费用归集状态 CAS + 状态审计 + 幂等键同事务。
 *
 * <p>GAD-10 未落地：仅落交接协议数据，不调用 GAD-10。交接记录同一费用同 sync_key 唯一；
 * 失败/重试复用同一行（attempt_count 在派发时递增：首次 trigger=1，每次 retry/trigger 复用 +1；
 * 成功/失败回写只刷新 last_attempt_at 与结果说明）。
 */
@Service
public class MeetingExpenseSyncTxService {

    static final String BIZ_SYNC = MeetingMinutesConstants.BIZ_SYNC;

    static final String BIZ_EXPENSE = MeetingMinutesConstants.BIZ_EXPENSE;

    private static final String SYNC_LOG_LABEL = "GAD会议费用归集交接记录";

    private static final String EXPENSE_LABEL = "GAD会议费用登记";

    private static final int STATUS_REASON_MAX_LENGTH =
            MeetingMinutesConstants.STATUS_LOG_REASON_MAX_LEN;

    private final MeetingExpenseSyncLogMapper syncLogMapper;

    private final MeetingExpenseMapper expenseMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public MeetingExpenseSyncTxService(MeetingExpenseSyncLogMapper syncLogMapper,
                                       MeetingExpenseMapper expenseMapper,
                                       AuditTrail auditTrail,
                                       IdempotencyGuard idempotencyGuard) {
        this.syncLogMapper = syncLogMapper;
        this.expenseMapper = expenseMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ------------------------------------------------------------ 首次发起归集：新建 PENDING 交接记录（attempt=1）

    @Transactional(rollbackFor = Exception.class)
    public Long triggerNew(MeetingExpenseSyncLog log, MeetingExpense expense,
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
        int rows = expenseMapper.update(null, Wrappers.<MeetingExpense>lambdaUpdate()
                .set(MeetingExpense::getGad10CollectStatus, MeetingMinutesConstants.COLLECT_PENDING)
                .set(MeetingExpense::getUpdatedAt, now)
                .eq(MeetingExpense::getId, expense.getId())
                .eq(MeetingExpense::getCompanyId, expense.getCompanyId())
                .eq(MeetingExpense::getRegistrationStatus,
                        MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED)
                .in(MeetingExpense::getGad10CollectStatus,
                        MeetingMinutesConstants.COLLECT_RETRYABLE_STATUSES));
        OptimisticLockUtils.checkUpdated(rows, EXPENSE_LABEL);
        auditTrail.logStatus(expense.getCompanyId(), BIZ_EXPENSE, expense.getId(),
                StatusLog.DIM_BUSINESS, expense.getGad10CollectStatus(),
                MeetingMinutesConstants.COLLECT_PENDING,
                MeetingMinutesConstants.ACTION_COLLECT_TRIGGER, operator,
                MeetingMinutesConstants.DEFAULT_EXPENSE_COLLECT_TRIGGER_REASON);
        idempotencyGuard.record(BIZ_SYNC, idempotencyKey, fingerprint, log.getId(),
                log.getCompanyId(), operator.getOperatorId());
        return log.getId();
    }

    // ------------------------------------------------------------ 重试：复用同一交接记录（attempt+1）并重置 PENDING

    @Transactional(rollbackFor = Exception.class)
    public void retry(MeetingExpenseSyncLog log, MeetingExpense expense, String reason,
                      OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int nextAttempt = (log.getAttemptCount() == null ? 0 : log.getAttemptCount()) + 1;
        int logRows = syncLogMapper.update(null, Wrappers.<MeetingExpenseSyncLog>lambdaUpdate()
                .set(MeetingExpenseSyncLog::getSyncStatus, MeetingMinutesConstants.SYNC_STATUS_PENDING)
                .set(MeetingExpenseSyncLog::getAttemptCount, nextAttempt)
                .set(MeetingExpenseSyncLog::getLastAttemptAt, now)
                .set(MeetingExpenseSyncLog::getResultMessage, null)
                .set(MeetingExpenseSyncLog::getUpdatedAt, now)
                .eq(MeetingExpenseSyncLog::getId, log.getId())
                .eq(MeetingExpenseSyncLog::getCompanyId, log.getCompanyId())
                .eq(MeetingExpenseSyncLog::getSyncStatus, log.getSyncStatus()));
        OptimisticLockUtils.checkUpdated(logRows, SYNC_LOG_LABEL);
        int expenseRows = expenseMapper.update(null, Wrappers.<MeetingExpense>lambdaUpdate()
                .set(MeetingExpense::getGad10CollectStatus, MeetingMinutesConstants.COLLECT_PENDING)
                .set(MeetingExpense::getUpdatedAt, now)
                .eq(MeetingExpense::getId, expense.getId())
                .eq(MeetingExpense::getCompanyId, expense.getCompanyId())
                .eq(MeetingExpense::getRegistrationStatus,
                        MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED)
                .in(MeetingExpense::getGad10CollectStatus,
                        MeetingMinutesConstants.COLLECT_RETRYABLE_STATUSES));
        OptimisticLockUtils.checkUpdated(expenseRows, EXPENSE_LABEL);
        String defaultReason = "重新发起会议费用归集（第" + nextAttempt + "次）";
        auditTrail.logStatus(expense.getCompanyId(), BIZ_EXPENSE, expense.getId(),
                StatusLog.DIM_BUSINESS, expense.getGad10CollectStatus(),
                MeetingMinutesConstants.COLLECT_PENDING,
                MeetingMinutesConstants.ACTION_COLLECT_RETRY, operator,
                truncate(MinutesSupport.defaultIfBlank(reason, defaultReason, STATUS_REASON_MAX_LENGTH)));
        idempotencyGuard.record(BIZ_SYNC, idempotencyKey, fingerprint, log.getId(),
                log.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 成功回写：交接 SUCCESS + 费用 SYNCED

    @Transactional(rollbackFor = Exception.class)
    public void markSuccess(MeetingExpenseSyncLog log, MeetingExpense expense, Long targetRecordId,
                            String resultMessage, OperatorContext operator,
                            String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int logRows = syncLogMapper.update(null, Wrappers.<MeetingExpenseSyncLog>lambdaUpdate()
                .set(MeetingExpenseSyncLog::getSyncStatus, MeetingMinutesConstants.SYNC_STATUS_SUCCESS)
                .set(MeetingExpenseSyncLog::getTargetRecordId, targetRecordId)
                .set(MeetingExpenseSyncLog::getResultMessage, resultMessage)
                .set(MeetingExpenseSyncLog::getLastAttemptAt, now)
                .set(MeetingExpenseSyncLog::getUpdatedAt, now)
                .eq(MeetingExpenseSyncLog::getId, log.getId())
                .eq(MeetingExpenseSyncLog::getCompanyId, log.getCompanyId())
                .eq(MeetingExpenseSyncLog::getSyncStatus, log.getSyncStatus()));
        OptimisticLockUtils.checkUpdated(logRows, SYNC_LOG_LABEL);
        int expenseRows = expenseMapper.update(null, Wrappers.<MeetingExpense>lambdaUpdate()
                .set(MeetingExpense::getGad10CollectStatus, MeetingMinutesConstants.COLLECT_SYNCED)
                .set(MeetingExpense::getGad10ExpenseId, targetRecordId)
                .set(MeetingExpense::getGad10SyncedAt, now)
                .set(MeetingExpense::getUpdatedAt, now)
                .eq(MeetingExpense::getId, expense.getId())
                .eq(MeetingExpense::getCompanyId, expense.getCompanyId())
                .eq(MeetingExpense::getRegistrationStatus,
                        MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED)
                .in(MeetingExpense::getGad10CollectStatus,
                        MeetingMinutesConstants.COLLECT_RETRYABLE_STATUSES));
        OptimisticLockUtils.checkUpdated(expenseRows, EXPENSE_LABEL);
        String defaultReason = MeetingMinutesConstants.DEFAULT_EXPENSE_COLLECT_SUCCESS_REASON
                + "：" + targetRecordId;
        auditTrail.logStatus(expense.getCompanyId(), BIZ_EXPENSE, expense.getId(),
                StatusLog.DIM_BUSINESS, expense.getGad10CollectStatus(),
                MeetingMinutesConstants.COLLECT_SYNCED,
                MeetingMinutesConstants.ACTION_COLLECT_SUCCESS, operator,
                truncate(MinutesSupport.defaultIfBlank(resultMessage, defaultReason,
                        STATUS_REASON_MAX_LENGTH)));
        idempotencyGuard.record(BIZ_SYNC, idempotencyKey, fingerprint, log.getId(),
                log.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 失败回写：交接 FAILED + 费用 FAILED（可重试）

    @Transactional(rollbackFor = Exception.class)
    public void markFailed(MeetingExpenseSyncLog log, MeetingExpense expense, String resultMessage,
                           OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int logRows = syncLogMapper.update(null, Wrappers.<MeetingExpenseSyncLog>lambdaUpdate()
                .set(MeetingExpenseSyncLog::getSyncStatus, MeetingMinutesConstants.SYNC_STATUS_FAILED)
                .set(MeetingExpenseSyncLog::getResultMessage, resultMessage)
                .set(MeetingExpenseSyncLog::getLastAttemptAt, now)
                .set(MeetingExpenseSyncLog::getUpdatedAt, now)
                .eq(MeetingExpenseSyncLog::getId, log.getId())
                .eq(MeetingExpenseSyncLog::getCompanyId, log.getCompanyId())
                .eq(MeetingExpenseSyncLog::getSyncStatus, log.getSyncStatus()));
        OptimisticLockUtils.checkUpdated(logRows, SYNC_LOG_LABEL);
        int expenseRows = expenseMapper.update(null, Wrappers.<MeetingExpense>lambdaUpdate()
                .set(MeetingExpense::getGad10CollectStatus, MeetingMinutesConstants.COLLECT_FAILED)
                .set(MeetingExpense::getUpdatedAt, now)
                .eq(MeetingExpense::getId, expense.getId())
                .eq(MeetingExpense::getCompanyId, expense.getCompanyId())
                .eq(MeetingExpense::getRegistrationStatus,
                        MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED)
                .in(MeetingExpense::getGad10CollectStatus,
                        MeetingMinutesConstants.COLLECT_RETRYABLE_STATUSES));
        OptimisticLockUtils.checkUpdated(expenseRows, EXPENSE_LABEL);
        auditTrail.logStatus(expense.getCompanyId(), BIZ_EXPENSE, expense.getId(),
                StatusLog.DIM_BUSINESS, expense.getGad10CollectStatus(),
                MeetingMinutesConstants.COLLECT_FAILED,
                MeetingMinutesConstants.ACTION_COLLECT_FAIL, operator, truncate(resultMessage));
        idempotencyGuard.record(BIZ_SYNC, idempotencyKey, fingerprint, log.getId(),
                log.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 冲销：仅 SUCCESS/SYNCED → REVERSED（保留 gad10_expense_id 追踪）

    @Transactional(rollbackFor = Exception.class)
    public void reverse(MeetingExpenseSyncLog log, MeetingExpense expense, String reason,
                        OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        String message = MinutesSupport.truncate(
                MeetingMinutesConstants.DEFAULT_EXPENSE_REVERSE_PREFIX + reason,
                MeetingMinutesConstants.RESULT_MESSAGE_MAX_LEN);
        int logRows = syncLogMapper.update(null, Wrappers.<MeetingExpenseSyncLog>lambdaUpdate()
                .set(MeetingExpenseSyncLog::getSyncStatus, MeetingMinutesConstants.SYNC_STATUS_REVERSED)
                .set(MeetingExpenseSyncLog::getResultMessage, message)
                .set(MeetingExpenseSyncLog::getUpdatedAt, now)
                .eq(MeetingExpenseSyncLog::getId, log.getId())
                .eq(MeetingExpenseSyncLog::getCompanyId, log.getCompanyId())
                .eq(MeetingExpenseSyncLog::getSyncStatus, MeetingMinutesConstants.SYNC_STATUS_SUCCESS));
        OptimisticLockUtils.checkUpdated(logRows, SYNC_LOG_LABEL);
        int expenseRows = expenseMapper.update(null, Wrappers.<MeetingExpense>lambdaUpdate()
                .set(MeetingExpense::getGad10CollectStatus, MeetingMinutesConstants.COLLECT_REVERSED)
                .set(MeetingExpense::getUpdatedAt, now)
                .eq(MeetingExpense::getId, expense.getId())
                .eq(MeetingExpense::getCompanyId, expense.getCompanyId())
                .eq(MeetingExpense::getRegistrationStatus,
                        MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED)
                .eq(MeetingExpense::getGad10CollectStatus, MeetingMinutesConstants.COLLECT_SYNCED));
        OptimisticLockUtils.checkUpdated(expenseRows, EXPENSE_LABEL);
        auditTrail.logStatus(expense.getCompanyId(), BIZ_EXPENSE, expense.getId(),
                StatusLog.DIM_BUSINESS, MeetingMinutesConstants.COLLECT_SYNCED,
                MeetingMinutesConstants.COLLECT_REVERSED,
                MeetingMinutesConstants.ACTION_COLLECT_REVERSE, operator, truncate(reason));
        idempotencyGuard.record(BIZ_SYNC, idempotencyKey, fingerprint, log.getId(),
                log.getCompanyId(), operator.getOperatorId());
    }

    private static String truncate(String value) {
        return MinutesSupport.truncate(value, STATUS_REASON_MAX_LENGTH);
    }
}
