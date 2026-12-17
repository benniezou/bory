package com.bory.gad.expense.finance.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.expense.finance.constants.ExpenseFinanceConstants;
import com.bory.gad.expense.finance.domain.ExpenseFinanceBatch;
import com.bory.gad.expense.finance.mapper.ExpenseFinanceBatchMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 财务交接批次写事务：统一发号(GAD_EXPENSE_FINANCE_BATCH → GAD-EFB)、行锁 + CAS 条件更新、
 * 状态审计(GAD_EXPENSE_FINANCE_BATCH)与幂等记录。批次不做物理删除，仅通过 CANCELLED 终态留存。
 */
@Service
public class ExpenseFinanceBatchTxService {

    private static final String BIZ = ExpenseFinanceConstants.BIZ_FINANCE_BATCH;

    private static final String LABEL = "财务交接批次";

    private final ExpenseFinanceBatchMapper batchMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public ExpenseFinanceBatchTxService(ExpenseFinanceBatchMapper batchMapper,
                                         AuditTrail auditTrail,
                                         IdempotencyGuard idempotencyGuard,
                                         BusinessNumberGenerator numberGenerator) {
        this.batchMapper = batchMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ExpenseFinanceBatch batch, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        batch.setId(null);
        batch.setBatchNo(numberGenerator.next(ExpenseFinanceConstants.NUMBER_FINANCE_BATCH, null));
        batch.setDocumentCount(0);
        batch.setTotalNetAmount(ExpenseFinanceSupport.scaled(batch.getTotalNetAmount()));
        batch.setTotalTaxAmount(ExpenseFinanceSupport.scaled(batch.getTotalTaxAmount()));
        batch.setTotalGrossAmount(ExpenseFinanceSupport.scaled(batch.getTotalGrossAmount()));
        batch.setBatchStatus(ExpenseFinanceConstants.BATCH_STATUS_CREATED);
        batch.setExternalBatchId(null);
        batch.setExternalResult(null);
        batch.setSentAt(null);
        batch.setCompletedAt(null);
        batch.setErrorMessage(null);
        batch.setCreatedBy(operator.getOperatorId());
        batch.setCreatedAt(now);
        batch.setUpdatedAt(now);
        try {
            batchMapper.insert(batch);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("财务交接批次号已存在");
        }
        auditTrail.logStatus(batch.getCompanyId(), BIZ, batch.getId(), StatusLog.DIM_BUSINESS,
                null, ExpenseFinanceConstants.BATCH_STATUS_CREATED,
                ExpenseFinanceConstants.ACTION_CREATE, operator,
                ExpenseFinanceSupport.truncate(reason,
                        ExpenseFinanceConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, batch.getId(),
                batch.getCompanyId(), operator.getOperatorId());
        return batch.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ExpenseFinanceBatch current, ExpenseFinanceBatch patch, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = batchMapper.update(null, Wrappers.<ExpenseFinanceBatch>lambdaUpdate()
                .set(ExpenseFinanceBatch::getBatchDate, patch.getBatchDate())
                .set(ExpenseFinanceBatch::getAccountingPeriod, patch.getAccountingPeriod())
                .set(ExpenseFinanceBatch::getCurrencyCode, patch.getCurrencyCode())
                .set(ExpenseFinanceBatch::getTotalNetAmount, patch.getTotalNetAmount())
                .set(ExpenseFinanceBatch::getTotalTaxAmount, patch.getTotalTaxAmount())
                .set(ExpenseFinanceBatch::getTotalGrossAmount, patch.getTotalGrossAmount())
                .set(ExpenseFinanceBatch::getUpdatedAt, now)
                .eq(ExpenseFinanceBatch::getId, current.getId())
                .eq(ExpenseFinanceBatch::getCompanyId, current.getCompanyId())
                .eq(ExpenseFinanceBatch::getBatchStatus,
                        ExpenseFinanceConstants.BATCH_STATUS_CREATED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getBatchStatus(), current.getBatchStatus(),
                ExpenseFinanceConstants.ACTION_UPDATE, operator,
                ExpenseFinanceSupport.truncate(reason,
                        ExpenseFinanceConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public ExpenseFinanceBatch validate(ExpenseFinanceBatch current, String reason,
                                        OperatorContext operator, String idempotencyKey,
                                        String fingerprint) {
        ExpenseFinanceBatch locked = requireLocked(current.getId(), current.getCompanyId());
        String fromStatus = locked.getBatchStatus();
        if (!ExpenseFinanceConstants.BATCH_STATUS_CREATED.equals(fromStatus)
                && !ExpenseFinanceConstants.BATCH_STATUS_VALIDATING.equals(fromStatus)) {
            throw new ServiceException("当前批次状态不允许校验：" + fromStatus);
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = batchMapper.update(null, Wrappers.<ExpenseFinanceBatch>lambdaUpdate()
                .set(ExpenseFinanceBatch::getBatchStatus,
                        ExpenseFinanceConstants.BATCH_STATUS_READY)
                .set(ExpenseFinanceBatch::getUpdatedAt, now)
                .eq(ExpenseFinanceBatch::getId, locked.getId())
                .eq(ExpenseFinanceBatch::getCompanyId, locked.getCompanyId())
                .eq(ExpenseFinanceBatch::getBatchStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                fromStatus, ExpenseFinanceConstants.BATCH_STATUS_READY,
                ExpenseFinanceConstants.ACTION_VALIDATE, operator,
                ExpenseFinanceSupport.truncate(reason,
                        ExpenseFinanceConstants.STATUS_LOG_REASON_MAX_LEN));
        locked.setBatchStatus(ExpenseFinanceConstants.BATCH_STATUS_READY);
        locked.setUpdatedAt(now);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
        return locked;
    }

    /**
     * 发送/重试：READY/FAILED/PARTIAL_FAILED → SENDING。首次发送生成并固化 external_batch_id
     * （无真实外部调用，仅生成协议批次号），重试必须复用原 external_batch_id，防止重复生成财务单据。
     */
    @Transactional(rollbackFor = Exception.class)
    public ExpenseFinanceBatch send(ExpenseFinanceBatch current, String reason,
                                     OperatorContext operator, String idempotencyKey,
                                     String fingerprint) {
        ExpenseFinanceBatch locked = requireLocked(current.getId(), current.getCompanyId());
        String fromStatus = locked.getBatchStatus();
        if (!ExpenseFinanceConstants.BATCH_SENDABLE_STATUSES.contains(fromStatus)) {
            throw new ServiceException("当前批次状态不允许发送：" + fromStatus);
        }
        LocalDateTime now = LocalDateTime.now();
        String externalBatchId = ExpenseFinanceSupport.trimToNull(locked.getExternalBatchId());
        if (externalBatchId == null) {
            externalBatchId = ExpenseFinanceSupport.truncate(
                    ExpenseFinanceConstants.EXTERNAL_BATCH_ID_PREFIX + locked.getBatchNo(),
                    ExpenseFinanceConstants.EXTERNAL_BATCH_ID_MAX_LEN);
        }
        LocalDateTime sentAt = locked.getSentAt() == null ? now : locked.getSentAt();
        int rows = batchMapper.update(null, Wrappers.<ExpenseFinanceBatch>lambdaUpdate()
                .set(ExpenseFinanceBatch::getBatchStatus,
                        ExpenseFinanceConstants.BATCH_STATUS_SENDING)
                .set(ExpenseFinanceBatch::getExternalBatchId, externalBatchId)
                .set(ExpenseFinanceBatch::getSentAt, sentAt)
                .set(ExpenseFinanceBatch::getCompletedAt, null)
                .set(ExpenseFinanceBatch::getErrorMessage, null)
                .set(ExpenseFinanceBatch::getUpdatedAt, now)
                .eq(ExpenseFinanceBatch::getId, locked.getId())
                .eq(ExpenseFinanceBatch::getCompanyId, locked.getCompanyId())
                .eq(ExpenseFinanceBatch::getBatchStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        String action = ExpenseFinanceConstants.BATCH_STATUS_READY.equals(fromStatus)
                ? ExpenseFinanceConstants.ACTION_SEND : ExpenseFinanceConstants.ACTION_RETRY;
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                fromStatus, ExpenseFinanceConstants.BATCH_STATUS_SENDING, action, operator,
                ExpenseFinanceSupport.truncate(reason,
                        ExpenseFinanceConstants.STATUS_LOG_REASON_MAX_LEN));
        locked.setBatchStatus(ExpenseFinanceConstants.BATCH_STATUS_SENDING);
        locked.setExternalBatchId(externalBatchId);
        locked.setSentAt(sentAt);
        locked.setCompletedAt(null);
        locked.setErrorMessage(null);
        locked.setUpdatedAt(now);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
        return locked;
    }

    /** 结果回写：SENDING → SUCCESS/PARTIAL_FAILED/FAILED，写入外部批次ID、返回摘要、时间与错误信息。 */
    @Transactional(rollbackFor = Exception.class)
    public ExpenseFinanceBatch markResult(ExpenseFinanceBatch current, ExpenseFinanceBatch patch,
                                          String reason, OperatorContext operator,
                                          String idempotencyKey, String fingerprint) {
        ExpenseFinanceBatch locked = requireLocked(current.getId(), current.getCompanyId());
        String fromStatus = locked.getBatchStatus();
        if (!ExpenseFinanceConstants.BATCH_STATUS_SENDING.equals(fromStatus)) {
            throw new ServiceException("仅 SENDING 状态批次可回写结果：" + fromStatus);
        }
        String targetStatus = patch.getBatchStatus();
        if (!ExpenseFinanceConstants.BATCH_RESULT_STATUSES.contains(targetStatus)) {
            throw new ServiceException("批次结果状态不正确：" + targetStatus);
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = batchMapper.update(null, Wrappers.<ExpenseFinanceBatch>lambdaUpdate()
                .set(ExpenseFinanceBatch::getBatchStatus, targetStatus)
                .set(ExpenseFinanceBatch::getExternalBatchId, patch.getExternalBatchId())
                .set(ExpenseFinanceBatch::getExternalResult, patch.getExternalResult())
                .set(ExpenseFinanceBatch::getErrorMessage, patch.getErrorMessage())
                .set(ExpenseFinanceBatch::getCompletedAt, patch.getCompletedAt())
                .set(ExpenseFinanceBatch::getUpdatedAt, now)
                .eq(ExpenseFinanceBatch::getId, locked.getId())
                .eq(ExpenseFinanceBatch::getCompanyId, locked.getCompanyId())
                .eq(ExpenseFinanceBatch::getBatchStatus, ExpenseFinanceConstants.BATCH_STATUS_SENDING));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                fromStatus, targetStatus, ExpenseFinanceConstants.ACTION_RESULT, operator,
                ExpenseFinanceSupport.truncate(reason,
                        ExpenseFinanceConstants.STATUS_LOG_REASON_MAX_LEN));
        locked.setBatchStatus(targetStatus);
        locked.setExternalBatchId(patch.getExternalBatchId());
        locked.setExternalResult(patch.getExternalResult());
        locked.setErrorMessage(patch.getErrorMessage());
        locked.setCompletedAt(patch.getCompletedAt());
        locked.setUpdatedAt(now);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
        return locked;
    }

    /** 取消：CREATED/VALIDATING/READY → CANCELLED 终态。 */
    @Transactional(rollbackFor = Exception.class)
    public ExpenseFinanceBatch cancel(ExpenseFinanceBatch current, String reason,
                                      OperatorContext operator, String idempotencyKey,
                                      String fingerprint) {
        ExpenseFinanceBatch locked = requireLocked(current.getId(), current.getCompanyId());
        String fromStatus = locked.getBatchStatus();
        if (!ExpenseFinanceConstants.isBatchLineMutable(fromStatus)) {
            throw new ServiceException("当前批次状态不允许取消：" + fromStatus);
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = batchMapper.update(null, Wrappers.<ExpenseFinanceBatch>lambdaUpdate()
                .set(ExpenseFinanceBatch::getBatchStatus,
                        ExpenseFinanceConstants.BATCH_STATUS_CANCELLED)
                .set(ExpenseFinanceBatch::getUpdatedAt, now)
                .eq(ExpenseFinanceBatch::getId, locked.getId())
                .eq(ExpenseFinanceBatch::getCompanyId, locked.getCompanyId())
                .eq(ExpenseFinanceBatch::getBatchStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                fromStatus, ExpenseFinanceConstants.BATCH_STATUS_CANCELLED,
                ExpenseFinanceConstants.ACTION_CANCEL, operator,
                ExpenseFinanceSupport.truncate(reason,
                        ExpenseFinanceConstants.STATUS_LOG_REASON_MAX_LEN));
        locked.setBatchStatus(ExpenseFinanceConstants.BATCH_STATUS_CANCELLED);
        locked.setUpdatedAt(now);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
        return locked;
    }

    private ExpenseFinanceBatch requireLocked(Long id, Long companyId) {
        ExpenseFinanceBatch locked = batchMapper.lockById(id);
        if (locked == null || companyId == null || !companyId.equals(locked.getCompanyId())) {
            throw new ServiceException("交接批次不存在");
        }
        return locked;
    }
}
