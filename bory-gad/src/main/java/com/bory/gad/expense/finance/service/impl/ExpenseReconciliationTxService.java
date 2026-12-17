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
import com.bory.gad.expense.finance.domain.ExpenseReconciliation;
import com.bory.gad.expense.finance.mapper.ExpenseReconciliationMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 财务对账写事务：发号(GAD_EXPENSE_RECONCILIATION → GAD-ERC)、行锁 + CAS 状态流转、
 * 审计(GAD_EXPENSE_RECONCILIATION)与幂等记录；无物理删除。
 */
@Service
public class ExpenseReconciliationTxService {

    private static final String BIZ = ExpenseFinanceConstants.BIZ_RECONCILIATION;

    private static final String LABEL = "财务对账记录";

    private final ExpenseReconciliationMapper reconciliationMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public ExpenseReconciliationTxService(ExpenseReconciliationMapper reconciliationMapper,
                                          AuditTrail auditTrail,
                                          IdempotencyGuard idempotencyGuard,
                                          BusinessNumberGenerator numberGenerator) {
        this.reconciliationMapper = reconciliationMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ExpenseReconciliation recon, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        recon.setId(null);
        recon.setReconciliationNo(numberGenerator.next(
                ExpenseFinanceConstants.NUMBER_RECONCILIATION, null));
        recon.setReconciliationStatus(ExpenseFinanceConstants.RECON_STATUS_OPEN);
        recon.setHandledBy(null);
        recon.setHandledAt(null);
        recon.setCreatedAt(now);
        try {
            reconciliationMapper.insert(recon);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("对账编号已存在");
        }
        auditTrail.logStatus(recon.getCompanyId(), BIZ, recon.getId(), StatusLog.DIM_BUSINESS,
                null, ExpenseFinanceConstants.RECON_STATUS_OPEN,
                ExpenseFinanceConstants.ACTION_CREATE, operator,
                ExpenseFinanceSupport.truncate(reason,
                        ExpenseFinanceConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, recon.getId(),
                recon.getCompanyId(), operator.getOperatorId());
        return recon.getId();
    }

    /** 确认：OPEN → CONFIRMED，记录处理人与处理时间；非 MATCHED 必须保留差异原因。 */
    @Transactional(rollbackFor = Exception.class)
    public ExpenseReconciliation confirm(ExpenseReconciliation current, String differenceReasonPatch,
                                         String reason, OperatorContext operator,
                                         String idempotencyKey, String fingerprint) {
        ExpenseReconciliation locked = requireLocked(current.getId(), current.getCompanyId());
        String fromStatus = locked.getReconciliationStatus();
        if (!ExpenseFinanceConstants.RECON_STATUS_OPEN.equals(fromStatus)) {
            throw new ServiceException("仅 OPEN 状态对账记录允许确认：" + fromStatus);
        }
        String finalReason = differenceReasonPatch != null
                ? differenceReasonPatch : locked.getDifferenceReason();
        requireReasonForNonMatched(locked, finalReason);
        LocalDateTime now = LocalDateTime.now();
        int rows = reconciliationMapper.update(null, Wrappers.<ExpenseReconciliation>lambdaUpdate()
                .set(ExpenseReconciliation::getReconciliationStatus,
                        ExpenseFinanceConstants.RECON_STATUS_CONFIRMED)
                .set(ExpenseReconciliation::getDifferenceReason, finalReason)
                .set(ExpenseReconciliation::getHandledBy, operator.getOperatorId())
                .set(ExpenseReconciliation::getHandledAt, now)
                .eq(ExpenseReconciliation::getId, locked.getId())
                .eq(ExpenseReconciliation::getCompanyId, locked.getCompanyId())
                .eq(ExpenseReconciliation::getReconciliationStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                fromStatus, ExpenseFinanceConstants.RECON_STATUS_CONFIRMED,
                ExpenseFinanceConstants.ACTION_CONFIRM, operator,
                ExpenseFinanceSupport.truncate(reason,
                        ExpenseFinanceConstants.STATUS_LOG_REASON_MAX_LEN));
        locked.setReconciliationStatus(ExpenseFinanceConstants.RECON_STATUS_CONFIRMED);
        locked.setDifferenceReason(finalReason);
        locked.setHandledBy(operator.getOperatorId());
        locked.setHandledAt(now);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
        return locked;
    }

    /** 关闭：OPEN/CONFIRMED → CLOSED 终态，记录处理人与处理时间。 */
    @Transactional(rollbackFor = Exception.class)
    public ExpenseReconciliation close(ExpenseReconciliation current, String differenceReasonPatch,
                                       String reason, OperatorContext operator,
                                       String idempotencyKey, String fingerprint) {
        ExpenseReconciliation locked = requireLocked(current.getId(), current.getCompanyId());
        String fromStatus = locked.getReconciliationStatus();
        if (!ExpenseFinanceConstants.canReconTransit(fromStatus,
                ExpenseFinanceConstants.RECON_STATUS_CLOSED)) {
            throw new ServiceException("当前对账状态不允许关闭：" + fromStatus);
        }
        String finalReason = differenceReasonPatch != null
                ? differenceReasonPatch : locked.getDifferenceReason();
        if (finalReason == null || finalReason.trim().isEmpty()) {
            throw new ServiceException("关闭对账记录必须填写差异原因");
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = reconciliationMapper.update(null, Wrappers.<ExpenseReconciliation>lambdaUpdate()
                .set(ExpenseReconciliation::getReconciliationStatus,
                        ExpenseFinanceConstants.RECON_STATUS_CLOSED)
                .set(ExpenseReconciliation::getDifferenceReason, finalReason)
                .set(ExpenseReconciliation::getHandledBy, operator.getOperatorId())
                .set(ExpenseReconciliation::getHandledAt, now)
                .eq(ExpenseReconciliation::getId, locked.getId())
                .eq(ExpenseReconciliation::getCompanyId, locked.getCompanyId())
                .eq(ExpenseReconciliation::getReconciliationStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                fromStatus, ExpenseFinanceConstants.RECON_STATUS_CLOSED,
                ExpenseFinanceConstants.ACTION_CLOSE, operator,
                ExpenseFinanceSupport.truncate(reason,
                        ExpenseFinanceConstants.STATUS_LOG_REASON_MAX_LEN));
        locked.setReconciliationStatus(ExpenseFinanceConstants.RECON_STATUS_CLOSED);
        locked.setDifferenceReason(finalReason);
        locked.setHandledBy(operator.getOperatorId());
        locked.setHandledAt(now);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
        return locked;
    }

    private void requireReasonForNonMatched(ExpenseReconciliation recon, String finalReason) {
        boolean matched = ExpenseFinanceConstants.RECON_RESULT_MATCHED
                .equals(recon.getReconciliationResult());
        if (!matched && (finalReason == null || finalReason.trim().isEmpty())) {
            throw new ServiceException("非 MATCHED 对账记录必须填写差异原因");
        }
    }

    private ExpenseReconciliation requireLocked(Long id, Long companyId) {
        ExpenseReconciliation locked = reconciliationMapper.lockById(id);
        if (locked == null || companyId == null || !companyId.equals(locked.getCompanyId())) {
            throw new ServiceException("对账记录不存在");
        }
        return locked;
    }
}
