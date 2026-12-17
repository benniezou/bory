package com.bory.gad.expense.allocation.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.expense.allocation.constants.ExpenseAllocationConstants;
import com.bory.gad.expense.allocation.domain.ExpenseAllocation;
import com.bory.gad.expense.allocation.mapper.ExpenseAllocationMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 费用分摊单写事务：落库、CAS 条件更新（状态/金额）、状态审计（GAD_EXPENSE_ALLOCATION）与幂等记录。
 * 无物理删除，仅通过 CANCELLED 终态留存历史。
 */
@Service
public class ExpenseAllocationTxService {

    private static final String BIZ = ExpenseAllocationConstants.BIZ_ALLOCATION;

    private static final String LABEL = "费用分摊单";

    private final ExpenseAllocationMapper allocationMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public ExpenseAllocationTxService(ExpenseAllocationMapper allocationMapper,
                                      AuditTrail auditTrail,
                                      IdempotencyGuard idempotencyGuard,
                                      BusinessNumberGenerator numberGenerator) {
        this.allocationMapper = allocationMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ExpenseAllocation allocation, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        allocation.setId(null);
        allocation.setAllocationNo(numberGenerator.next(
                ExpenseAllocationConstants.NUMBER_ALLOCATION, null));
        allocation.setAllocationStatus(ExpenseAllocationConstants.ALLOCATION_STATUS_DRAFT);
        allocation.setConfirmedBy(null);
        allocation.setConfirmedAt(null);
        allocation.setCreatedBy(operator.getOperatorId());
        allocation.setCreatedAt(now);
        allocation.setUpdatedAt(now);
        try {
            allocationMapper.insert(allocation);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("分摊单号已存在");
        }
        auditTrail.logStatus(allocation.getCompanyId(), BIZ, allocation.getId(),
                StatusLog.DIM_BUSINESS, null, allocation.getAllocationStatus(),
                ExpenseAllocationConstants.ACTION_CREATE, operator,
                ExpenseAllocationSupport.truncate(reason,
                        ExpenseAllocationConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, allocation.getId(),
                allocation.getCompanyId(), operator.getOperatorId());
        return allocation.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ExpenseAllocation current, ExpenseAllocation patch, BigDecimal allocated,
                       BigDecimal remaining, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = allocationMapper.update(null, Wrappers.<ExpenseAllocation>lambdaUpdate()
                .set(ExpenseAllocation::getRuleId, patch.getRuleId())
                .set(ExpenseAllocation::getRuleVersion, patch.getRuleVersion())
                .set(ExpenseAllocation::getAllocationDate, patch.getAllocationDate())
                .set(ExpenseAllocation::getCurrencyCode, patch.getCurrencyCode())
                .set(ExpenseAllocation::getTotalAmount, patch.getTotalAmount())
                .set(ExpenseAllocation::getAllocatedAmount, allocated)
                .set(ExpenseAllocation::getRemainingAmount, remaining)
                .set(ExpenseAllocation::getAllocationRemark, patch.getAllocationRemark())
                .set(ExpenseAllocation::getUpdatedAt, now)
                .eq(ExpenseAllocation::getId, current.getId())
                .eq(ExpenseAllocation::getCompanyId, current.getCompanyId())
                .eq(ExpenseAllocation::getAllocationStatus,
                        ExpenseAllocationConstants.ALLOCATION_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getAllocationStatus(), current.getAllocationStatus(),
                ExpenseAllocationConstants.ACTION_UPDATE, operator,
                ExpenseAllocationSupport.truncate(reason,
                        ExpenseAllocationConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void recalc(ExpenseAllocation current, BigDecimal allocated, BigDecimal remaining,
                       String reason, OperatorContext operator, String idempotencyKey,
                       String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = allocationMapper.update(null, Wrappers.<ExpenseAllocation>lambdaUpdate()
                .set(ExpenseAllocation::getAllocatedAmount, allocated)
                .set(ExpenseAllocation::getRemainingAmount, remaining)
                .set(ExpenseAllocation::getUpdatedAt, now)
                .eq(ExpenseAllocation::getId, current.getId())
                .eq(ExpenseAllocation::getCompanyId, current.getCompanyId())
                .eq(ExpenseAllocation::getAllocationStatus,
                        ExpenseAllocationConstants.ALLOCATION_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getAllocationStatus(), current.getAllocationStatus(),
                ExpenseAllocationConstants.ACTION_RECALC, operator,
                ExpenseAllocationSupport.truncate(reason,
                        ExpenseAllocationConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void confirm(ExpenseAllocation current, BigDecimal allocated, String reason,
                        OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = allocationMapper.update(null, Wrappers.<ExpenseAllocation>lambdaUpdate()
                .set(ExpenseAllocation::getAllocationStatus,
                        ExpenseAllocationConstants.ALLOCATION_STATUS_CONFIRMED)
                .set(ExpenseAllocation::getAllocatedAmount, allocated)
                .set(ExpenseAllocation::getRemainingAmount, BigDecimal.ZERO)
                .set(ExpenseAllocation::getConfirmedBy, operator.getOperatorId())
                .set(ExpenseAllocation::getConfirmedAt, now)
                .set(ExpenseAllocation::getUpdatedAt, now)
                .eq(ExpenseAllocation::getId, current.getId())
                .eq(ExpenseAllocation::getCompanyId, current.getCompanyId())
                .eq(ExpenseAllocation::getAllocationStatus,
                        ExpenseAllocationConstants.ALLOCATION_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getAllocationStatus(),
                ExpenseAllocationConstants.ALLOCATION_STATUS_CONFIRMED,
                ExpenseAllocationConstants.ACTION_CONFIRM, operator,
                ExpenseAllocationSupport.truncate(reason,
                        ExpenseAllocationConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(ExpenseAllocation current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = allocationMapper.update(null, Wrappers.<ExpenseAllocation>lambdaUpdate()
                .set(ExpenseAllocation::getAllocationStatus,
                        ExpenseAllocationConstants.ALLOCATION_STATUS_CANCELLED)
                .set(ExpenseAllocation::getUpdatedAt, now)
                .eq(ExpenseAllocation::getId, current.getId())
                .eq(ExpenseAllocation::getCompanyId, current.getCompanyId())
                .eq(ExpenseAllocation::getAllocationStatus, current.getAllocationStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getAllocationStatus(), ExpenseAllocationConstants.ALLOCATION_STATUS_CANCELLED,
                ExpenseAllocationConstants.ACTION_CANCEL, operator,
                ExpenseAllocationSupport.truncate(reason,
                        ExpenseAllocationConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
