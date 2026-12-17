package com.bory.gad.expense.bill.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.expense.bill.constants.ExpenseBillConstants;
import com.bory.gad.expense.bill.domain.ExpenseAdjustment;
import com.bory.gad.expense.bill.mapper.ExpenseAdjustmentMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 行政费用调整/冲销写事务：统一发号落库、状态 CAS、审计（GAD_EXPENSE_ADJUSTMENT）与幂等记录。
 *
 * <p>调整单号由 BusinessNumberGenerator 按 GAD_EXPENSE_ADJUSTMENT 规则生成（GAD-EADJ + 6 位序列）。
 */
@Service
public class ExpenseAdjustmentTxService {

    private static final String BIZ = ExpenseBillConstants.BIZ_ADJUSTMENT;

    private static final String LABEL = "行政费用调整单";

    private final ExpenseAdjustmentMapper adjustmentMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public ExpenseAdjustmentTxService(ExpenseAdjustmentMapper adjustmentMapper,
                                      AuditTrail auditTrail,
                                      IdempotencyGuard idempotencyGuard,
                                      BusinessNumberGenerator numberGenerator) {
        this.adjustmentMapper = adjustmentMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ExpenseAdjustment adjustment, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        adjustment.setId(null);
        adjustment.setAdjustmentNo(numberGenerator.next(ExpenseBillConstants.NUMBER_ADJUSTMENT, null));
        adjustment.setAdjustmentStatus(ExpenseBillConstants.ADJ_STATUS_DRAFT);
        adjustment.setReviewedBy(null);
        adjustment.setReviewedAt(null);
        adjustment.setCreatedBy(operator.getOperatorId());
        adjustment.setCreatedAt(now);
        try {
            adjustmentMapper.insert(adjustment);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("调整单号已存在");
        }
        auditTrail.logStatus(adjustment.getCompanyId(), BIZ, adjustment.getId(), StatusLog.DIM_BUSINESS,
                null, ExpenseBillConstants.ADJ_STATUS_DRAFT, ExpenseBillConstants.ACTION_CREATE, operator,
                ExpenseBillSupport.truncate(reason, ExpenseBillConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, adjustment.getId(),
                adjustment.getCompanyId(), operator.getOperatorId());
        return adjustment.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ExpenseAdjustment current, ExpenseAdjustment patch, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = adjustmentMapper.update(null, Wrappers.<ExpenseAdjustment>lambdaUpdate()
                .set(ExpenseAdjustment::getOriginalExpenseId, patch.getOriginalExpenseId())
                .set(ExpenseAdjustment::getAdjustmentType, patch.getAdjustmentType())
                .set(ExpenseAdjustment::getAdjustmentReason, patch.getAdjustmentReason())
                .set(ExpenseAdjustment::getAdjustmentAmount, patch.getAdjustmentAmount())
                .set(ExpenseAdjustment::getCurrencyCode, patch.getCurrencyCode())
                .set(ExpenseAdjustment::getAdjustmentDate, patch.getAdjustmentDate())
                .eq(ExpenseAdjustment::getId, current.getId())
                .eq(ExpenseAdjustment::getCompanyId, current.getCompanyId())
                .eq(ExpenseAdjustment::getAdjustmentStatus, ExpenseBillConstants.ADJ_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getAdjustmentStatus(), current.getAdjustmentStatus(),
                ExpenseBillConstants.ACTION_UPDATE, operator,
                ExpenseBillSupport.truncate(reason, ExpenseBillConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void confirm(ExpenseAdjustment current, String reason, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = adjustmentMapper.update(null, Wrappers.<ExpenseAdjustment>lambdaUpdate()
                .set(ExpenseAdjustment::getAdjustmentStatus, ExpenseBillConstants.ADJ_STATUS_CONFIRMED)
                .set(ExpenseAdjustment::getReviewedBy, operator.getOperatorId())
                .set(ExpenseAdjustment::getReviewedAt, now)
                .eq(ExpenseAdjustment::getId, current.getId())
                .eq(ExpenseAdjustment::getCompanyId, current.getCompanyId())
                .eq(ExpenseAdjustment::getAdjustmentStatus, ExpenseBillConstants.ADJ_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                ExpenseBillConstants.ADJ_STATUS_DRAFT, ExpenseBillConstants.ADJ_STATUS_CONFIRMED,
                ExpenseBillConstants.ACTION_CONFIRM, operator,
                ExpenseBillSupport.truncate(reason, ExpenseBillConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void post(ExpenseAdjustment current, String reason, OperatorContext operator,
                     String idempotencyKey, String fingerprint) {
        int rows = adjustmentMapper.update(null, Wrappers.<ExpenseAdjustment>lambdaUpdate()
                .set(ExpenseAdjustment::getAdjustmentStatus, ExpenseBillConstants.ADJ_STATUS_POSTED)
                .eq(ExpenseAdjustment::getId, current.getId())
                .eq(ExpenseAdjustment::getCompanyId, current.getCompanyId())
                .eq(ExpenseAdjustment::getAdjustmentStatus, ExpenseBillConstants.ADJ_STATUS_CONFIRMED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                ExpenseBillConstants.ADJ_STATUS_CONFIRMED, ExpenseBillConstants.ADJ_STATUS_POSTED,
                ExpenseBillConstants.ACTION_POST, operator,
                ExpenseBillSupport.truncate(reason, ExpenseBillConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(ExpenseAdjustment current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = adjustmentMapper.update(null, Wrappers.<ExpenseAdjustment>lambdaUpdate()
                .set(ExpenseAdjustment::getAdjustmentStatus, ExpenseBillConstants.ADJ_STATUS_CANCELLED)
                .eq(ExpenseAdjustment::getId, current.getId())
                .eq(ExpenseAdjustment::getCompanyId, current.getCompanyId())
                .eq(ExpenseAdjustment::getAdjustmentStatus, current.getAdjustmentStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getAdjustmentStatus(), ExpenseBillConstants.ADJ_STATUS_CANCELLED,
                ExpenseBillConstants.ACTION_CANCEL, operator,
                ExpenseBillSupport.truncate(reason, ExpenseBillConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
