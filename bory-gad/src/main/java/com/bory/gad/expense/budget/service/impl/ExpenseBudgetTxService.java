package com.bory.gad.expense.budget.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.expense.budget.constants.ExpenseBudgetConstants;
import com.bory.gad.expense.budget.domain.ExpenseBudget;
import com.bory.gad.expense.budget.mapper.ExpenseBudgetMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 行政费用预算写事务：统一发号(GAD_EXPENSE_BUDGET)、CAS 条件更新、状态审计(GAD_EXPENSE_BUDGET)与幂等记录。
 */
@Service
public class ExpenseBudgetTxService {

    private static final String BIZ = ExpenseBudgetConstants.BIZ_BUDGET;

    private static final String LABEL = "行政费用预算";

    private final ExpenseBudgetMapper budgetMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public ExpenseBudgetTxService(ExpenseBudgetMapper budgetMapper,
                                  AuditTrail auditTrail,
                                  IdempotencyGuard idempotencyGuard,
                                  BusinessNumberGenerator numberGenerator) {
        this.budgetMapper = budgetMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ExpenseBudget budget, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        budget.setId(null);
        budget.setBudgetNo(numberGenerator.next(ExpenseBudgetConstants.NUMBER_BUDGET, null));
        budget.setBudgetStatus(ExpenseBudgetConstants.BUDGET_STATUS_DRAFT);
        budget.setCreatedBy(operator.getOperatorId());
        budget.setCreatedAt(now);
        budget.setUpdatedBy(operator.getOperatorId());
        budget.setUpdatedAt(now);
        try {
            budgetMapper.insert(budget);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("预算编号已存在");
        }
        auditTrail.logStatus(budget.getCompanyId(), BIZ, budget.getId(), StatusLog.DIM_BUSINESS,
                null, ExpenseBudgetConstants.BUDGET_STATUS_DRAFT,
                ExpenseBudgetConstants.ACTION_CREATE, operator,
                ExpenseBudgetSupport.truncate(reason,
                        ExpenseBudgetConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, budget.getId(),
                budget.getCompanyId(), operator.getOperatorId());
        return budget.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ExpenseBudget current, ExpenseBudget patch, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        BigDecimal currentAvailable = ExpenseBudgetSupport.scaled(current.getAvailableAmount());
        int rows = budgetMapper.update(null, Wrappers.<ExpenseBudget>lambdaUpdate()
                .set(ExpenseBudget::getBudgetName, patch.getBudgetName())
                .set(ExpenseBudget::getBudgetPeriodId, patch.getBudgetPeriodId())
                .set(ExpenseBudget::getExpenseCategoryId, patch.getExpenseCategoryId())
                .set(ExpenseBudget::getDepartmentId, patch.getDepartmentId())
                .set(ExpenseBudget::getCostCenterCode, patch.getCostCenterCode())
                .set(ExpenseBudget::getCurrencyCode, patch.getCurrencyCode())
                .set(ExpenseBudget::getBudgetAmount, patch.getBudgetAmount())
                .set(ExpenseBudget::getAvailableAmount, patch.getAvailableAmount())
                .set(ExpenseBudget::getControlMode, patch.getControlMode())
                .set(ExpenseBudget::getUpdatedBy, operator.getOperatorId())
                .set(ExpenseBudget::getUpdatedAt, now)
                .eq(ExpenseBudget::getId, current.getId())
                .eq(ExpenseBudget::getCompanyId, current.getCompanyId())
                .eq(ExpenseBudget::getBudgetStatus, ExpenseBudgetConstants.BUDGET_STATUS_DRAFT)
                .eq(ExpenseBudget::getAvailableAmount, currentAvailable));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getBudgetStatus(), current.getBudgetStatus(),
                ExpenseBudgetConstants.ACTION_UPDATE, operator,
                ExpenseBudgetSupport.truncate(reason,
                        ExpenseBudgetConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(ExpenseBudget current, String targetStatus, String reason,
                             OperatorContext operator, String idempotencyKey,
                             String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = budgetMapper.update(null, Wrappers.<ExpenseBudget>lambdaUpdate()
                .set(ExpenseBudget::getBudgetStatus, targetStatus)
                .set(ExpenseBudget::getUpdatedBy, operator.getOperatorId())
                .set(ExpenseBudget::getUpdatedAt, now)
                .eq(ExpenseBudget::getId, current.getId())
                .eq(ExpenseBudget::getCompanyId, current.getCompanyId())
                .eq(ExpenseBudget::getBudgetStatus, current.getBudgetStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getBudgetStatus(), targetStatus,
                ExpenseBudgetConstants.ACTION_STATUS_CHANGE, operator,
                ExpenseBudgetSupport.truncate(reason,
                        ExpenseBudgetConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void recalc(ExpenseBudget current, BigDecimal newAvailable, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        BigDecimal currentAvailable = ExpenseBudgetSupport.scaled(current.getAvailableAmount());
        int rows = budgetMapper.update(null, Wrappers.<ExpenseBudget>lambdaUpdate()
                .set(ExpenseBudget::getAvailableAmount, ExpenseBudgetSupport.scaled(newAvailable))
                .set(ExpenseBudget::getUpdatedBy, operator.getOperatorId())
                .set(ExpenseBudget::getUpdatedAt, now)
                .eq(ExpenseBudget::getId, current.getId())
                .eq(ExpenseBudget::getCompanyId, current.getCompanyId())
                .eq(ExpenseBudget::getBudgetStatus, current.getBudgetStatus())
                .eq(ExpenseBudget::getAvailableAmount, currentAvailable));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getBudgetStatus(), current.getBudgetStatus(),
                ExpenseBudgetConstants.ACTION_RECALC, operator,
                ExpenseBudgetSupport.truncate(reason,
                        ExpenseBudgetConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
