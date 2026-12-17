package com.bory.gad.dorm.fee.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.service.IDormBusinessHistoryService;
import com.bory.gad.dorm.fee.constants.DormFeeConstants;
import com.bory.gad.dorm.fee.domain.DormBill;
import com.bory.gad.dorm.fee.domain.DormExpenseSyncLog;
import com.bory.gad.dorm.fee.mapper.DormBillMapper;
import com.bory.gad.dorm.fee.mapper.DormExpenseSyncLogMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 宿舍费用归集交接写事务（gad_dormitory_expense_sync_log 联动 gad_dormitory_bill.gad10_collect_status，07.6 #6）：
 * 交接记录 CAS + 账单归集状态 CAS + 账单业务历史（businessType=BILL，businessId=billId）+ 状态审计（GAD_DORM_BILL）
 * + 幂等键同事务。
 *
 * <p>GAD-10 尚未实现：仅落交接协议数据与载荷快照，不调用 GAD-10、不生成财务凭证/付款。
 * 交接记录同一账单同 sync_key 唯一；失败/重试复用同一行（attempt_count 递增：
 * 首次 trigger=1，每次 trigger 复用/retry +1），成功/失败回写刷新 last_attempt_at 与结果说明。
 */
@Service
public class DormExpenseSyncTxService {

    static final String BIZ_SYNC = DormFeeConstants.BIZ_EXPENSE_SYNC;

    private static final String SYNC_LOG_LABEL = "宿舍费用归集交接记录";

    private static final String BILL_LABEL = "宿舍费用账单";

    private static final int STATUS_REASON_MAX_LENGTH = DormBaseConstants.STATUS_LOG_REASON_MAX_LEN;

    private final DormExpenseSyncLogMapper syncLogMapper;

    private final DormBillMapper billMapper;

    private final IDormBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public DormExpenseSyncTxService(DormExpenseSyncLogMapper syncLogMapper,
                                    DormBillMapper billMapper,
                                    IDormBusinessHistoryService businessHistoryService,
                                    AuditTrail auditTrail,
                                    IdempotencyGuard idempotencyGuard) {
        this.syncLogMapper = syncLogMapper;
        this.billMapper = billMapper;
        this.businessHistoryService = businessHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ------------------------------------------------------------ 首次发起归集：新建 PENDING 交接记录（attempt=1）

    @Transactional(rollbackFor = Exception.class)
    public Long triggerNew(DormExpenseSyncLog log, DormBill bill, String reason,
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
        int billRows = billMapper.update(null, Wrappers.<DormBill>lambdaUpdate()
                .set(DormBill::getGad10CollectStatus, DormFeeConstants.COLLECT_PENDING)
                .set(DormBill::getUpdatedAt, now)
                .eq(DormBill::getId, bill.getId())
                .eq(DormBill::getCompanyId, bill.getCompanyId())
                .in(DormBill::getBillStatus, DormFeeConstants.SYNCABLE_BILL_STATUSES)
                .in(DormBill::getGad10CollectStatus, DormFeeConstants.COLLECT_RETRYABLE_STATUSES));
        OptimisticLockUtils.checkUpdated(billRows, BILL_LABEL);
        DormBill after = DormFeeSupport.copyBill(bill);
        after.setGad10CollectStatus(DormFeeConstants.COLLECT_PENDING);
        after.setUpdatedAt(now);
        recordHistoryAndAudit(bill, after,
                DormFeeConstants.COLLECT_PENDING, DormFeeConstants.ACTION_SYNC_TRIGGER, reason, operator);
        idempotencyGuard.record(BIZ_SYNC, idempotencyKey, fingerprint, log.getId(),
                log.getCompanyId(), operator.getOperatorId());
        return log.getId();
    }

    // ------------------------------------------------------------ 重试/复用：同一交接记录（attempt+1，刷新载荷快照）并重置 PENDING

    @Transactional(rollbackFor = Exception.class)
    public void retry(DormExpenseSyncLog log, DormBill bill, String payloadSnapshot, String reason,
                      OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int nextAttempt = (log.getAttemptCount() == null ? 0 : log.getAttemptCount()) + 1;
        int logRows = syncLogMapper.update(null, Wrappers.<DormExpenseSyncLog>lambdaUpdate()
                .set(DormExpenseSyncLog::getSyncStatus, DormFeeConstants.SYNC_STATUS_PENDING)
                .set(DormExpenseSyncLog::getAttemptCount, nextAttempt)
                .set(DormExpenseSyncLog::getLastAttemptAt, now)
                .set(DormExpenseSyncLog::getResultMessage, null)
                .set(DormExpenseSyncLog::getPayloadSnapshot, payloadSnapshot)
                .set(DormExpenseSyncLog::getUpdatedAt, now)
                .eq(DormExpenseSyncLog::getId, log.getId())
                .eq(DormExpenseSyncLog::getCompanyId, log.getCompanyId())
                .eq(DormExpenseSyncLog::getSyncStatus, log.getSyncStatus()));
        OptimisticLockUtils.checkUpdated(logRows, SYNC_LOG_LABEL);
        int billRows = billMapper.update(null, Wrappers.<DormBill>lambdaUpdate()
                .set(DormBill::getGad10CollectStatus, DormFeeConstants.COLLECT_PENDING)
                .set(DormBill::getUpdatedAt, now)
                .eq(DormBill::getId, bill.getId())
                .eq(DormBill::getCompanyId, bill.getCompanyId())
                .in(DormBill::getBillStatus, DormFeeConstants.SYNCABLE_BILL_STATUSES)
                .in(DormBill::getGad10CollectStatus, DormFeeConstants.COLLECT_RETRYABLE_STATUSES));
        OptimisticLockUtils.checkUpdated(billRows, BILL_LABEL);
        DormBill after = DormFeeSupport.copyBill(bill);
        after.setGad10CollectStatus(DormFeeConstants.COLLECT_PENDING);
        after.setUpdatedAt(now);
        String defaultReason = DormFeeConstants.DEFAULT_SYNC_RE_TRIGGER_REASON + "（第" + nextAttempt + "次）";
        recordHistoryAndAudit(bill, after, DormFeeConstants.COLLECT_PENDING,
                DormFeeConstants.ACTION_SYNC_RETRY,
                DormFeeSupport.defaultIfBlank(reason, defaultReason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN),
                operator);
        idempotencyGuard.record(BIZ_SYNC, idempotencyKey, fingerprint, log.getId(),
                log.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 成功回写：交接 SUCCESS + 账单 SYNCED

    @Transactional(rollbackFor = Exception.class)
    public void markSuccess(DormExpenseSyncLog log, DormBill bill, Long targetRecordId,
                            String resultMessage, OperatorContext operator,
                            String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        String message = DormFeeSupport.defaultIfBlank(resultMessage,
                DormFeeConstants.SYNC_SUCCESS_DEFAULT_MESSAGE, DormFeeConstants.RESULT_MESSAGE_MAX_LEN);
        int logRows = syncLogMapper.update(null, Wrappers.<DormExpenseSyncLog>lambdaUpdate()
                .set(DormExpenseSyncLog::getSyncStatus, DormFeeConstants.SYNC_STATUS_SUCCESS)
                .set(DormExpenseSyncLog::getTargetRecordId, targetRecordId)
                .set(DormExpenseSyncLog::getResultMessage, message)
                .set(DormExpenseSyncLog::getLastAttemptAt, now)
                .set(DormExpenseSyncLog::getUpdatedAt, now)
                .eq(DormExpenseSyncLog::getId, log.getId())
                .eq(DormExpenseSyncLog::getCompanyId, log.getCompanyId())
                .eq(DormExpenseSyncLog::getSyncStatus, log.getSyncStatus()));
        OptimisticLockUtils.checkUpdated(logRows, SYNC_LOG_LABEL);
        int billRows = billMapper.update(null, Wrappers.<DormBill>lambdaUpdate()
                .set(DormBill::getGad10CollectStatus, DormFeeConstants.COLLECT_SYNCED)
                .set(DormBill::getGad10ExpenseId, targetRecordId)
                .set(DormBill::getGad10SyncedAt, now)
                .set(DormBill::getUpdatedAt, now)
                .eq(DormBill::getId, bill.getId())
                .eq(DormBill::getCompanyId, bill.getCompanyId())
                .in(DormBill::getBillStatus, DormFeeConstants.SYNCABLE_BILL_STATUSES)
                .in(DormBill::getGad10CollectStatus, DormFeeConstants.COLLECT_RETRYABLE_STATUSES));
        OptimisticLockUtils.checkUpdated(billRows, BILL_LABEL);
        DormBill after = DormFeeSupport.copyBill(bill);
        after.setGad10CollectStatus(DormFeeConstants.COLLECT_SYNCED);
        after.setGad10ExpenseId(targetRecordId);
        after.setGad10SyncedAt(now);
        after.setUpdatedAt(now);
        recordHistoryAndAudit(bill, after, DormFeeConstants.COLLECT_SYNCED,
                DormFeeConstants.ACTION_SYNC_SUCCESS, message, operator);
        idempotencyGuard.record(BIZ_SYNC, idempotencyKey, fingerprint, log.getId(),
                log.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 失败回写：交接 FAILED + 账单 FAILED（可重试）

    @Transactional(rollbackFor = Exception.class)
    public void markFailed(DormExpenseSyncLog log, DormBill bill, String resultMessage,
                           OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int logRows = syncLogMapper.update(null, Wrappers.<DormExpenseSyncLog>lambdaUpdate()
                .set(DormExpenseSyncLog::getSyncStatus, DormFeeConstants.SYNC_STATUS_FAILED)
                .set(DormExpenseSyncLog::getResultMessage, resultMessage)
                .set(DormExpenseSyncLog::getLastAttemptAt, now)
                .set(DormExpenseSyncLog::getUpdatedAt, now)
                .eq(DormExpenseSyncLog::getId, log.getId())
                .eq(DormExpenseSyncLog::getCompanyId, log.getCompanyId())
                .eq(DormExpenseSyncLog::getSyncStatus, log.getSyncStatus()));
        OptimisticLockUtils.checkUpdated(logRows, SYNC_LOG_LABEL);
        int billRows = billMapper.update(null, Wrappers.<DormBill>lambdaUpdate()
                .set(DormBill::getGad10CollectStatus, DormFeeConstants.COLLECT_FAILED)
                .set(DormBill::getUpdatedAt, now)
                .eq(DormBill::getId, bill.getId())
                .eq(DormBill::getCompanyId, bill.getCompanyId())
                .in(DormBill::getBillStatus, DormFeeConstants.SYNCABLE_BILL_STATUSES)
                .in(DormBill::getGad10CollectStatus, DormFeeConstants.COLLECT_RETRYABLE_STATUSES));
        OptimisticLockUtils.checkUpdated(billRows, BILL_LABEL);
        DormBill after = DormFeeSupport.copyBill(bill);
        after.setGad10CollectStatus(DormFeeConstants.COLLECT_FAILED);
        after.setUpdatedAt(now);
        recordHistoryAndAudit(bill, after, DormFeeConstants.COLLECT_FAILED,
                DormFeeConstants.ACTION_SYNC_FAIL, resultMessage, operator);
        idempotencyGuard.record(BIZ_SYNC, idempotencyKey, fingerprint, log.getId(),
                log.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 冲销：仅 SUCCESS/SYNCED → REVERSED（保留 gad10_expense_id/gad10_synced_at 追踪）

    @Transactional(rollbackFor = Exception.class)
    public void reverse(DormExpenseSyncLog log, DormBill bill, String reason,
                        OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        String message = DormFeeSupport.truncate(DormFeeConstants.SYNC_REVERSE_PREFIX + reason,
                DormFeeConstants.RESULT_MESSAGE_MAX_LEN);
        int logRows = syncLogMapper.update(null, Wrappers.<DormExpenseSyncLog>lambdaUpdate()
                .set(DormExpenseSyncLog::getSyncStatus, DormFeeConstants.SYNC_STATUS_REVERSED)
                .set(DormExpenseSyncLog::getResultMessage, message)
                .set(DormExpenseSyncLog::getUpdatedAt, now)
                .eq(DormExpenseSyncLog::getId, log.getId())
                .eq(DormExpenseSyncLog::getCompanyId, log.getCompanyId())
                .eq(DormExpenseSyncLog::getSyncStatus, DormFeeConstants.SYNC_STATUS_SUCCESS));
        OptimisticLockUtils.checkUpdated(logRows, SYNC_LOG_LABEL);
        int billRows = billMapper.update(null, Wrappers.<DormBill>lambdaUpdate()
                .set(DormBill::getGad10CollectStatus, DormFeeConstants.COLLECT_REVERSED)
                .set(DormBill::getUpdatedAt, now)
                .eq(DormBill::getId, bill.getId())
                .eq(DormBill::getCompanyId, bill.getCompanyId())
                .in(DormBill::getBillStatus, DormFeeConstants.SYNCABLE_BILL_STATUSES)
                .eq(DormBill::getGad10CollectStatus, DormFeeConstants.COLLECT_SYNCED));
        OptimisticLockUtils.checkUpdated(billRows, BILL_LABEL);
        DormBill after = DormFeeSupport.copyBill(bill);
        after.setGad10CollectStatus(DormFeeConstants.COLLECT_REVERSED);
        after.setUpdatedAt(now);
        recordHistoryAndAudit(bill, after, DormFeeConstants.COLLECT_REVERSED,
                DormFeeConstants.ACTION_SYNC_REVERSE, reason, operator);
        idempotencyGuard.record(BIZ_SYNC, idempotencyKey, fingerprint, log.getId(),
                log.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 内部：留痕

    private void recordHistoryAndAudit(DormBill before, DormBill after, String targetCollectStatus,
                                       String action, String reason, OperatorContext operator) {
        businessHistoryService.record(before.getCompanyId(), DormBaseConstants.BUSINESS_BILL,
                before.getId(), DormBaseConstants.BIZ_CHANGE_STATUS,
                DormFeeSupport.billSnapshot(before), DormFeeSupport.billSnapshot(after),
                DormFeeSupport.truncate(reason, DormFeeConstants.REASON_MAX_LEN), operator.getOperatorId());
        auditTrail.logStatus(before.getCompanyId(), DormFeeConstants.BIZ_BILL, before.getId(),
                StatusLog.DIM_BUSINESS, before.getGad10CollectStatus(), targetCollectStatus, action,
                operator, DormFeeSupport.truncate(reason, STATUS_REASON_MAX_LENGTH));
    }
}
