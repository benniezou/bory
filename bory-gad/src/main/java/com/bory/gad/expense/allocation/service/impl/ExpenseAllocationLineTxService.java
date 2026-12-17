package com.bory.gad.expense.allocation.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.expense.allocation.constants.ExpenseAllocationConstants;
import com.bory.gad.expense.allocation.domain.ExpenseAllocation;
import com.bory.gad.expense.allocation.domain.ExpenseAllocationLine;
import com.bory.gad.expense.allocation.mapper.ExpenseAllocationLineMapper;
import com.bory.gad.expense.allocation.mapper.ExpenseAllocationMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 费用分摊明细写事务：明细增改删/整体替换、分摊单金额联动（仅 DRAFT 状态 CAS 条件更新）、
 * 审计（businessType=GAD_EXPENSE_ALLOCATION_LINE）与幂等记录。
 */
@Service
public class ExpenseAllocationLineTxService {

    private static final String BIZ = ExpenseAllocationConstants.BIZ_ALLOCATION_LINE;

    private static final String LINE_LABEL = "费用分摊明细";

    private static final String ALLOCATION_LABEL = "费用分摊单";

    private final ExpenseAllocationLineMapper lineMapper;

    private final ExpenseAllocationMapper allocationMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ExpenseAllocationLineTxService(ExpenseAllocationLineMapper lineMapper,
                                          ExpenseAllocationMapper allocationMapper,
                                          AuditTrail auditTrail,
                                          IdempotencyGuard idempotencyGuard) {
        this.lineMapper = lineMapper;
        this.allocationMapper = allocationMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long add(ExpenseAllocation allocation, ExpenseAllocationLine line, BigDecimal allocated,
                    BigDecimal remaining, String reason, OperatorContext operator,
                    String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        line.setId(null);
        line.setAllocationId(allocation.getId());
        line.setCreatedAt(now);
        try {
            lineMapper.insert(line);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("分摊明细行号已存在");
        }
        syncAllocationAmounts(allocation, allocated, remaining);
        auditTrail.logStatus(allocation.getCompanyId(), BIZ, line.getId(), StatusLog.DIM_BUSINESS,
                allocation.getAllocationStatus(), allocation.getAllocationStatus(),
                ExpenseAllocationConstants.ACTION_ADD, operator,
                ExpenseAllocationSupport.truncate(reason,
                        ExpenseAllocationConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, line.getId(),
                allocation.getCompanyId(), operator.getOperatorId());
        return line.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ExpenseAllocation allocation, ExpenseAllocationLine current,
                       ExpenseAllocationLine patch, BigDecimal allocated, BigDecimal remaining,
                       String reason, OperatorContext operator, String idempotencyKey,
                       String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = lineMapper.update(null, Wrappers.<ExpenseAllocationLine>lambdaUpdate()
                .set(ExpenseAllocationLine::getTargetCompanyId, patch.getTargetCompanyId())
                .set(ExpenseAllocationLine::getTargetDepartmentId, patch.getTargetDepartmentId())
                .set(ExpenseAllocationLine::getTargetCostCenter, patch.getTargetCostCenter())
                .set(ExpenseAllocationLine::getTargetProjectCode, patch.getTargetProjectCode())
                .set(ExpenseAllocationLine::getAllocationRatio, patch.getAllocationRatio())
                .set(ExpenseAllocationLine::getAllocationBasisValue,
                        patch.getAllocationBasisValue())
                .set(ExpenseAllocationLine::getAllocatedAmount, patch.getAllocatedAmount())
                .set(ExpenseAllocationLine::getCurrencyCode, patch.getCurrencyCode())
                .set(ExpenseAllocationLine::getLineRemark, patch.getLineRemark())
                .eq(ExpenseAllocationLine::getId, current.getId())
                .eq(ExpenseAllocationLine::getAllocationId, current.getAllocationId())
                .eq(ExpenseAllocationLine::getLineNo, current.getLineNo()));
        OptimisticLockUtils.checkUpdated(rows, LINE_LABEL);
        syncAllocationAmounts(allocation, allocated, remaining);
        auditTrail.logStatus(allocation.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                allocation.getAllocationStatus(), allocation.getAllocationStatus(),
                ExpenseAllocationConstants.ACTION_UPDATE, operator,
                ExpenseAllocationSupport.truncate(reason,
                        ExpenseAllocationConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                allocation.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(ExpenseAllocation allocation, ExpenseAllocationLine current,
                       BigDecimal allocated, BigDecimal remaining, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = lineMapper.delete(Wrappers.<ExpenseAllocationLine>lambdaQuery()
                .eq(ExpenseAllocationLine::getId, current.getId())
                .eq(ExpenseAllocationLine::getAllocationId, current.getAllocationId())
                .eq(ExpenseAllocationLine::getLineNo, current.getLineNo()));
        OptimisticLockUtils.checkUpdated(rows, LINE_LABEL);
        syncAllocationAmounts(allocation, allocated, remaining);
        auditTrail.logStatus(allocation.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                allocation.getAllocationStatus(), allocation.getAllocationStatus(),
                ExpenseAllocationConstants.ACTION_DELETE, operator,
                ExpenseAllocationSupport.truncate(reason,
                        ExpenseAllocationConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                allocation.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void replace(ExpenseAllocation allocation, List<ExpenseAllocationLine> lines,
                        BigDecimal allocated, BigDecimal remaining, String reason,
                        OperatorContext operator, String idempotencyKey, String fingerprint) {
        lineMapper.delete(Wrappers.<ExpenseAllocationLine>lambdaQuery()
                .eq(ExpenseAllocationLine::getAllocationId, allocation.getId()));
        LocalDateTime now = LocalDateTime.now();
        for (ExpenseAllocationLine line : lines) {
            line.setId(null);
            line.setAllocationId(allocation.getId());
            line.setCreatedAt(now);
            try {
                lineMapper.insert(line);
            } catch (DuplicateKeyException ex) {
                throw new ServiceException("分摊明细行号已存在");
            }
        }
        syncAllocationAmounts(allocation, allocated, remaining);
        auditTrail.logStatus(allocation.getCompanyId(), BIZ, allocation.getId(),
                StatusLog.DIM_BUSINESS, allocation.getAllocationStatus(),
                allocation.getAllocationStatus(), ExpenseAllocationConstants.ACTION_REPLACE,
                operator, ExpenseAllocationSupport.truncate(reason,
                        ExpenseAllocationConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, allocation.getId(),
                allocation.getCompanyId(), operator.getOperatorId());
    }

    /** 分摊单金额联动：仅 DRAFT 可写，状态 CAS 更新 allocated/remaining，并带原已分摊金额条件防止并发覆盖。 */
    private void syncAllocationAmounts(ExpenseAllocation allocation, BigDecimal allocated,
                                       BigDecimal remaining) {
        LocalDateTime now = LocalDateTime.now();
        int rows = allocationMapper.update(null, Wrappers.<ExpenseAllocation>lambdaUpdate()
                .set(ExpenseAllocation::getAllocatedAmount, allocated)
                .set(ExpenseAllocation::getRemainingAmount, remaining)
                .set(ExpenseAllocation::getUpdatedAt, now)
                .eq(ExpenseAllocation::getId, allocation.getId())
                .eq(ExpenseAllocation::getCompanyId, allocation.getCompanyId())
                .eq(ExpenseAllocation::getAllocationStatus,
                        ExpenseAllocationConstants.ALLOCATION_STATUS_DRAFT)
                .eq(ExpenseAllocation::getAllocatedAmount,
                        allocation.getAllocatedAmount() == null
                                ? BigDecimal.ZERO : allocation.getAllocatedAmount()));
        OptimisticLockUtils.checkUpdated(rows, ALLOCATION_LABEL);
    }
}
