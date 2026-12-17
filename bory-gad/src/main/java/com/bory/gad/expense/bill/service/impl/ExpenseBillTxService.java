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
import com.bory.gad.expense.bill.domain.ExpenseBill;
import com.bory.gad.expense.bill.mapper.ExpenseBillMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 行政费用单写事务：统一发号落库、version 乐观锁 + 状态 CAS、状态审计（GAD_EXPENSE）与幂等记录。
 *
 * <p>费用单号由 BusinessNumberGenerator 按 GAD_EXPENSE 规则生成（GAD-EXP + 6 位序列），不接受手工指定。
 */
@Service
public class ExpenseBillTxService {

    private static final String BIZ = ExpenseBillConstants.BIZ_BILL;

    private static final String LABEL = "行政费用单";

    private final ExpenseBillMapper billMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public ExpenseBillTxService(ExpenseBillMapper billMapper,
                                AuditTrail auditTrail,
                                IdempotencyGuard idempotencyGuard,
                                BusinessNumberGenerator numberGenerator) {
        this.billMapper = billMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ExpenseBill bill, String actionCode, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        bill.setId(null);
        bill.setExpenseNo(numberGenerator.next(ExpenseBillConstants.NUMBER_BILL, null));
        bill.setExpenseStatus(ExpenseBillConstants.BILL_STATUS_DRAFT);
        bill.setVersion(0);
        bill.setCreatedBy(operator.getOperatorId());
        bill.setCreatedAt(now);
        bill.setUpdatedBy(operator.getOperatorId());
        bill.setUpdatedAt(now);
        try {
            billMapper.insert(bill);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("费用单号已存在");
        }
        auditTrail.logStatus(bill.getCompanyId(), BIZ, bill.getId(), StatusLog.DIM_BUSINESS,
                null, ExpenseBillConstants.BILL_STATUS_DRAFT, actionCode, operator,
                ExpenseBillSupport.truncate(reason, ExpenseBillConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, bill.getId(),
                bill.getCompanyId(), operator.getOperatorId());
        return bill.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ExpenseBill current, ExpenseBill patch, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int currentVersion = ExpenseBillSupport.versionOf(current.getVersion());
        int rows = billMapper.update(null, Wrappers.<ExpenseBill>lambdaUpdate()
                .set(ExpenseBill::getSiteId, patch.getSiteId())
                .set(ExpenseBill::getExpenseTitle, patch.getExpenseTitle())
                .set(ExpenseBill::getExpenseType, patch.getExpenseType())
                .set(ExpenseBill::getSourceDomain, patch.getSourceDomain())
                .set(ExpenseBill::getSourceBusinessType, patch.getSourceBusinessType())
                .set(ExpenseBill::getSourceBusinessId, patch.getSourceBusinessId())
                .set(ExpenseBill::getSourceBusinessNo, patch.getSourceBusinessNo())
                .set(ExpenseBill::getSourceLineId, patch.getSourceLineId())
                .set(ExpenseBill::getSourceEventId, patch.getSourceEventId())
                .set(ExpenseBill::getExpenseCategoryId, patch.getExpenseCategoryId())
                .set(ExpenseBill::getExpenseCategorySnapshot, patch.getExpenseCategorySnapshot())
                .set(ExpenseBill::getExpenseDate, patch.getExpenseDate())
                .set(ExpenseBill::getAccountingDate, patch.getAccountingDate())
                .set(ExpenseBill::getDepartmentId, patch.getDepartmentId())
                .set(ExpenseBill::getDepartmentName, patch.getDepartmentName())
                .set(ExpenseBill::getResponsibleEmployeeId, patch.getResponsibleEmployeeId())
                .set(ExpenseBill::getResponsibleName, patch.getResponsibleName())
                .set(ExpenseBill::getSupplierId, patch.getSupplierId())
                .set(ExpenseBill::getSupplierName, patch.getSupplierName())
                .set(ExpenseBill::getInvoiceNo, patch.getInvoiceNo())
                .set(ExpenseBill::getInvoiceDate, patch.getInvoiceDate())
                .set(ExpenseBill::getInvoiceType, patch.getInvoiceType())
                .set(ExpenseBill::getCurrencyCode, patch.getCurrencyCode())
                .set(ExpenseBill::getExchangeRate, patch.getExchangeRate())
                .set(ExpenseBill::getNetAmount, patch.getNetAmount())
                .set(ExpenseBill::getTaxAmount, patch.getTaxAmount())
                .set(ExpenseBill::getGrossAmount, patch.getGrossAmount())
                .set(ExpenseBill::getBaseCurrencyCode, patch.getBaseCurrencyCode())
                .set(ExpenseBill::getBaseNetAmount, patch.getBaseNetAmount())
                .set(ExpenseBill::getBaseTaxAmount, patch.getBaseTaxAmount())
                .set(ExpenseBill::getBaseGrossAmount, patch.getBaseGrossAmount())
                .set(ExpenseBill::getExpenseDescription, patch.getExpenseDescription())
                .set(ExpenseBill::getVersion, currentVersion + 1)
                .set(ExpenseBill::getUpdatedBy, operator.getOperatorId())
                .set(ExpenseBill::getUpdatedAt, now)
                .eq(ExpenseBill::getId, current.getId())
                .eq(ExpenseBill::getCompanyId, current.getCompanyId())
                .eq(ExpenseBill::getExpenseStatus, ExpenseBillConstants.BILL_STATUS_DRAFT)
                .eq(ExpenseBill::getVersion, currentVersion));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getExpenseStatus(), current.getExpenseStatus(),
                ExpenseBillConstants.ACTION_UPDATE, operator,
                ExpenseBillSupport.truncate(reason, ExpenseBillConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void submit(ExpenseBill current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int currentVersion = ExpenseBillSupport.versionOf(current.getVersion());
        int rows = billMapper.update(null, Wrappers.<ExpenseBill>lambdaUpdate()
                .set(ExpenseBill::getExpenseStatus, ExpenseBillConstants.BILL_STATUS_SUBMITTED)
                .set(ExpenseBill::getReviewResult, ExpenseBillConstants.REVIEW_PENDING)
                .set(ExpenseBill::getReviewComment, null)
                .set(ExpenseBill::getReviewedBy, null)
                .set(ExpenseBill::getReviewedAt, null)
                .set(ExpenseBill::getConfirmedBy, null)
                .set(ExpenseBill::getConfirmedAt, null)
                .set(ExpenseBill::getVersion, currentVersion + 1)
                .set(ExpenseBill::getUpdatedBy, operator.getOperatorId())
                .set(ExpenseBill::getUpdatedAt, now)
                .eq(ExpenseBill::getId, current.getId())
                .eq(ExpenseBill::getCompanyId, current.getCompanyId())
                .eq(ExpenseBill::getExpenseStatus, ExpenseBillConstants.BILL_STATUS_DRAFT)
                .eq(ExpenseBill::getVersion, currentVersion));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                ExpenseBillConstants.BILL_STATUS_DRAFT, ExpenseBillConstants.BILL_STATUS_SUBMITTED,
                ExpenseBillConstants.ACTION_SUBMIT, operator,
                ExpenseBillSupport.truncate(reason, ExpenseBillConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void approve(ExpenseBill current, String reviewComment, String reason, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int currentVersion = ExpenseBillSupport.versionOf(current.getVersion());
        int rows = billMapper.update(null, Wrappers.<ExpenseBill>lambdaUpdate()
                .set(ExpenseBill::getExpenseStatus, ExpenseBillConstants.BILL_STATUS_CONFIRMED)
                .set(ExpenseBill::getReviewResult, ExpenseBillConstants.REVIEW_APPROVED)
                .set(ExpenseBill::getReviewComment, reviewComment)
                .set(ExpenseBill::getReviewedBy, operator.getOperatorId())
                .set(ExpenseBill::getReviewedAt, now)
                .set(ExpenseBill::getConfirmedBy, operator.getOperatorId())
                .set(ExpenseBill::getConfirmedAt, now)
                .set(ExpenseBill::getVersion, currentVersion + 1)
                .set(ExpenseBill::getUpdatedBy, operator.getOperatorId())
                .set(ExpenseBill::getUpdatedAt, now)
                .eq(ExpenseBill::getId, current.getId())
                .eq(ExpenseBill::getCompanyId, current.getCompanyId())
                .eq(ExpenseBill::getExpenseStatus, ExpenseBillConstants.BILL_STATUS_SUBMITTED)
                .eq(ExpenseBill::getVersion, currentVersion));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                ExpenseBillConstants.BILL_STATUS_SUBMITTED, ExpenseBillConstants.BILL_STATUS_CONFIRMED,
                ExpenseBillConstants.ACTION_APPROVE, operator,
                ExpenseBillSupport.truncate(reason, ExpenseBillConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void reject(ExpenseBill current, String reviewComment, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int currentVersion = ExpenseBillSupport.versionOf(current.getVersion());
        int rows = billMapper.update(null, Wrappers.<ExpenseBill>lambdaUpdate()
                .set(ExpenseBill::getExpenseStatus, ExpenseBillConstants.BILL_STATUS_REJECTED)
                .set(ExpenseBill::getReviewResult, ExpenseBillConstants.REVIEW_REJECTED)
                .set(ExpenseBill::getReviewComment, reviewComment)
                .set(ExpenseBill::getReviewedBy, operator.getOperatorId())
                .set(ExpenseBill::getReviewedAt, now)
                .set(ExpenseBill::getConfirmedBy, null)
                .set(ExpenseBill::getConfirmedAt, null)
                .set(ExpenseBill::getVersion, currentVersion + 1)
                .set(ExpenseBill::getUpdatedBy, operator.getOperatorId())
                .set(ExpenseBill::getUpdatedAt, now)
                .eq(ExpenseBill::getId, current.getId())
                .eq(ExpenseBill::getCompanyId, current.getCompanyId())
                .eq(ExpenseBill::getExpenseStatus, ExpenseBillConstants.BILL_STATUS_SUBMITTED)
                .eq(ExpenseBill::getVersion, currentVersion));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                ExpenseBillConstants.BILL_STATUS_SUBMITTED, ExpenseBillConstants.BILL_STATUS_REJECTED,
                ExpenseBillConstants.ACTION_REJECT, operator,
                ExpenseBillSupport.truncate(reason, ExpenseBillConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void returnToDraft(ExpenseBill current, String reviewComment, String reason,
                              OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int currentVersion = ExpenseBillSupport.versionOf(current.getVersion());
        int rows = billMapper.update(null, Wrappers.<ExpenseBill>lambdaUpdate()
                .set(ExpenseBill::getExpenseStatus, ExpenseBillConstants.BILL_STATUS_DRAFT)
                .set(ExpenseBill::getReviewResult, ExpenseBillConstants.REVIEW_RETURNED)
                .set(ExpenseBill::getReviewComment, reviewComment)
                .set(ExpenseBill::getReviewedBy, operator.getOperatorId())
                .set(ExpenseBill::getReviewedAt, now)
                .set(ExpenseBill::getConfirmedBy, null)
                .set(ExpenseBill::getConfirmedAt, null)
                .set(ExpenseBill::getVersion, currentVersion + 1)
                .set(ExpenseBill::getUpdatedBy, operator.getOperatorId())
                .set(ExpenseBill::getUpdatedAt, now)
                .eq(ExpenseBill::getId, current.getId())
                .eq(ExpenseBill::getCompanyId, current.getCompanyId())
                .eq(ExpenseBill::getExpenseStatus, ExpenseBillConstants.BILL_STATUS_SUBMITTED)
                .eq(ExpenseBill::getVersion, currentVersion));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                ExpenseBillConstants.BILL_STATUS_SUBMITTED, ExpenseBillConstants.BILL_STATUS_DRAFT,
                ExpenseBillConstants.ACTION_RETURN, operator,
                ExpenseBillSupport.truncate(reason, ExpenseBillConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(ExpenseBill current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int currentVersion = ExpenseBillSupport.versionOf(current.getVersion());
        int rows = billMapper.update(null, Wrappers.<ExpenseBill>lambdaUpdate()
                .set(ExpenseBill::getExpenseStatus, ExpenseBillConstants.BILL_STATUS_CANCELLED)
                .set(ExpenseBill::getVersion, currentVersion + 1)
                .set(ExpenseBill::getUpdatedBy, operator.getOperatorId())
                .set(ExpenseBill::getUpdatedAt, now)
                .eq(ExpenseBill::getId, current.getId())
                .eq(ExpenseBill::getCompanyId, current.getCompanyId())
                .eq(ExpenseBill::getExpenseStatus, current.getExpenseStatus())
                .eq(ExpenseBill::getVersion, currentVersion));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getExpenseStatus(), ExpenseBillConstants.BILL_STATUS_CANCELLED,
                ExpenseBillConstants.ACTION_CANCEL, operator,
                ExpenseBillSupport.truncate(reason, ExpenseBillConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void post(ExpenseBill current, String financeStatus, String financeDocumentNo, String reason,
                     OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int currentVersion = ExpenseBillSupport.versionOf(current.getVersion());
        int rows = billMapper.update(null, Wrappers.<ExpenseBill>lambdaUpdate()
                .set(ExpenseBill::getExpenseStatus, ExpenseBillConstants.BILL_STATUS_POSTED)
                .set(ExpenseBill::getFinanceStatus, financeStatus)
                .set(ExpenseBill::getFinanceDocumentNo, financeDocumentNo)
                .set(ExpenseBill::getFinancePostedAt, now)
                .set(ExpenseBill::getVersion, currentVersion + 1)
                .set(ExpenseBill::getUpdatedBy, operator.getOperatorId())
                .set(ExpenseBill::getUpdatedAt, now)
                .eq(ExpenseBill::getId, current.getId())
                .eq(ExpenseBill::getCompanyId, current.getCompanyId())
                .eq(ExpenseBill::getExpenseStatus, ExpenseBillConstants.BILL_STATUS_CONFIRMED)
                .eq(ExpenseBill::getVersion, currentVersion));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                ExpenseBillConstants.BILL_STATUS_CONFIRMED, ExpenseBillConstants.BILL_STATUS_POSTED,
                ExpenseBillConstants.ACTION_POST, operator,
                ExpenseBillSupport.truncate(reason, ExpenseBillConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void close(ExpenseBill current, String reason, OperatorContext operator,
                      String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int currentVersion = ExpenseBillSupport.versionOf(current.getVersion());
        int rows = billMapper.update(null, Wrappers.<ExpenseBill>lambdaUpdate()
                .set(ExpenseBill::getExpenseStatus, ExpenseBillConstants.BILL_STATUS_CLOSED)
                .set(ExpenseBill::getVersion, currentVersion + 1)
                .set(ExpenseBill::getUpdatedBy, operator.getOperatorId())
                .set(ExpenseBill::getUpdatedAt, now)
                .eq(ExpenseBill::getId, current.getId())
                .eq(ExpenseBill::getCompanyId, current.getCompanyId())
                .eq(ExpenseBill::getExpenseStatus, ExpenseBillConstants.BILL_STATUS_POSTED)
                .eq(ExpenseBill::getVersion, currentVersion));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                ExpenseBillConstants.BILL_STATUS_POSTED, ExpenseBillConstants.BILL_STATUS_CLOSED,
                ExpenseBillConstants.ACTION_CLOSE, operator,
                ExpenseBillSupport.truncate(reason, ExpenseBillConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
