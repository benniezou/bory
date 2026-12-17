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
import com.bory.gad.expense.budget.domain.ExpenseBudgetAdjustment;
import com.bory.gad.expense.budget.mapper.ExpenseBudgetAdjustmentMapper;
import com.bory.gad.expense.budget.mapper.ExpenseBudgetMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 预算调整单写事务：统一发号(GAD_EXPENSE_BUDGET_ADJUSTMENT)；确认时在同一事务内按预算 ID 升序加行锁
 * (lockById SELECT ... FOR UPDATE)，以旧余额与状态做 CAS 条件更新预算 adjusted/available，任一失败整体回滚。
 */
@Service
public class ExpenseBudgetAdjustmentTxService {

    private static final String BIZ = ExpenseBudgetConstants.BIZ_BUDGET_ADJUSTMENT;

    private static final String BUDGET_BIZ = ExpenseBudgetConstants.BIZ_BUDGET;

    private static final String LABEL = "预算调整单";

    private final ExpenseBudgetAdjustmentMapper adjustmentMapper;

    private final ExpenseBudgetMapper budgetMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public ExpenseBudgetAdjustmentTxService(ExpenseBudgetAdjustmentMapper adjustmentMapper,
                                            ExpenseBudgetMapper budgetMapper,
                                            AuditTrail auditTrail,
                                            IdempotencyGuard idempotencyGuard,
                                            BusinessNumberGenerator numberGenerator) {
        this.adjustmentMapper = adjustmentMapper;
        this.budgetMapper = budgetMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ExpenseBudgetAdjustment adjustment, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        adjustment.setId(null);
        adjustment.setAdjustmentNo(numberGenerator.next(
                ExpenseBudgetConstants.NUMBER_ADJUSTMENT, null));
        adjustment.setAdjustmentStatus(ExpenseBudgetConstants.ADJUSTMENT_STATUS_DRAFT);
        adjustment.setReviewedBy(null);
        adjustment.setReviewedAt(null);
        adjustment.setCreatedBy(operator.getOperatorId());
        adjustment.setCreatedAt(now);
        try {
            adjustmentMapper.insert(adjustment);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("预算调整单号已存在");
        }
        auditTrail.logStatus(adjustment.getCompanyId(), BIZ, adjustment.getId(),
                StatusLog.DIM_BUSINESS, null,
                ExpenseBudgetConstants.ADJUSTMENT_STATUS_DRAFT,
                ExpenseBudgetConstants.ACTION_CREATE, operator,
                ExpenseBudgetSupport.truncate(reason,
                        ExpenseBudgetConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, adjustment.getId(),
                adjustment.getCompanyId(), operator.getOperatorId());
        return adjustment.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ExpenseBudgetAdjustment current, ExpenseBudgetAdjustment patch, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = adjustmentMapper.update(null, Wrappers.<ExpenseBudgetAdjustment>lambdaUpdate()
                .set(ExpenseBudgetAdjustment::getBudgetId, patch.getBudgetId())
                .set(ExpenseBudgetAdjustment::getAdjustmentType, patch.getAdjustmentType())
                .set(ExpenseBudgetAdjustment::getAdjustmentAmount, patch.getAdjustmentAmount())
                .set(ExpenseBudgetAdjustment::getCurrencyCode, patch.getCurrencyCode())
                .set(ExpenseBudgetAdjustment::getSourceBudgetId, patch.getSourceBudgetId())
                .set(ExpenseBudgetAdjustment::getTargetBudgetId, patch.getTargetBudgetId())
                .set(ExpenseBudgetAdjustment::getAdjustmentReason, patch.getAdjustmentReason())
                .eq(ExpenseBudgetAdjustment::getId, current.getId())
                .eq(ExpenseBudgetAdjustment::getCompanyId, current.getCompanyId())
                .eq(ExpenseBudgetAdjustment::getAdjustmentStatus,
                        ExpenseBudgetConstants.ADJUSTMENT_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(),
                StatusLog.DIM_BUSINESS, current.getAdjustmentStatus(),
                current.getAdjustmentStatus(), ExpenseBudgetConstants.ACTION_UPDATE, operator,
                ExpenseBudgetSupport.truncate(reason,
                        ExpenseBudgetConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(ExpenseBudgetAdjustment current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = adjustmentMapper.update(null, Wrappers.<ExpenseBudgetAdjustment>lambdaUpdate()
                .set(ExpenseBudgetAdjustment::getAdjustmentStatus,
                        ExpenseBudgetConstants.ADJUSTMENT_STATUS_CANCELLED)
                .eq(ExpenseBudgetAdjustment::getId, current.getId())
                .eq(ExpenseBudgetAdjustment::getCompanyId, current.getCompanyId())
                .eq(ExpenseBudgetAdjustment::getAdjustmentStatus, current.getAdjustmentStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(),
                StatusLog.DIM_BUSINESS, current.getAdjustmentStatus(),
                ExpenseBudgetConstants.ADJUSTMENT_STATUS_CANCELLED,
                ExpenseBudgetConstants.ACTION_CANCEL, operator,
                ExpenseBudgetSupport.truncate(reason,
                        ExpenseBudgetConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    /**
     * 确认预算调整单：锁预算行 → 校验状态/币种/可用金额 → CAS 置调整单 CONFIRMED（reviewed_by/at）→
     * CAS 更新预算 adjusted/available → 写审计与幂等记录。TRANSFER 同时更新调出与调入两张预算，任一失败整体回滚。
     */
    @Transactional(rollbackFor = Exception.class)
    public void confirm(ExpenseBudgetAdjustment current, OperatorContext operator, String reason,
                        String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        String type = current.getAdjustmentType();
        BigDecimal amount = ExpenseBudgetSupport.scaled(current.getAdjustmentAmount());
        Long companyId = current.getCompanyId();
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("调整金额必须大于 0");
        }
        if (ExpenseBudgetConstants.ADJUSTMENT_TYPE_TRANSFER.equals(type)) {
            confirmTransfer(current, operator, reason, now, amount, companyId, idempotencyKey,
                    fingerprint);
        } else if (ExpenseBudgetConstants.ADJUSTMENT_TYPE_INCREASE.equals(type)
                || ExpenseBudgetConstants.ADJUSTMENT_TYPE_DECREASE.equals(type)) {
            confirmSingle(current, type, operator, reason, now, amount, companyId, idempotencyKey,
                    fingerprint);
        } else {
            throw new ServiceException("预算调整类型不正确：" + type);
        }
    }

    private void confirmSingle(ExpenseBudgetAdjustment current, String type,
                               OperatorContext operator, String reason, LocalDateTime now,
                               BigDecimal amount, Long companyId, String idempotencyKey,
                               String fingerprint) {
        Long budgetId = current.getBudgetId();
        if (budgetId == null || budgetId <= 0L) {
            throw new ServiceException("预算ID不能为空");
        }
        ExpenseBudget budget = budgetMapper.lockById(budgetId);
        if (budget == null || !companyId.equals(budget.getCompanyId())) {
            throw new ServiceException("行政费用预算不存在");
        }
        assertAdjustmentAllowed(budget);
        assertCurrencyMatch(current, budget);

        BigDecimal budgetAmount = ExpenseBudgetSupport.scaled(budget.getBudgetAmount());
        BigDecimal adjustedOld = ExpenseBudgetSupport.scaled(budget.getAdjustedAmount());
        BigDecimal consumedOld = ExpenseBudgetSupport.scaled(budget.getConsumedAmount());
        BigDecimal actualOld = ExpenseBudgetSupport.scaled(budget.getActualAmount());
        BigDecimal adjustedNew;
        if (ExpenseBudgetConstants.ADJUSTMENT_TYPE_INCREASE.equals(type)) {
            adjustedNew = adjustedOld.add(amount);
        } else {
            adjustedNew = adjustedOld.subtract(amount);
        }
        BigDecimal availableNew = ExpenseBudgetSupport.available(budgetAmount, adjustedNew,
                consumedOld);
        if (availableNew.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("调减后预算可用金额不能为负数：当前可用 "
                    + ExpenseBudgetSupport.decimal(ExpenseBudgetSupport.available(budgetAmount,
                    adjustedOld, consumedOld)) + "，本次调减 " + ExpenseBudgetSupport.decimal(amount));
        }
        markConfirmed(current, operator, now);
        ExpenseBudgetSupport.updateBalances(budgetMapper, budget, adjustedNew, consumedOld,
                actualOld, availableNew, operator.getOperatorId(), now);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                ExpenseBudgetConstants.ADJUSTMENT_STATUS_DRAFT,
                ExpenseBudgetConstants.ADJUSTMENT_STATUS_CONFIRMED,
                ExpenseBudgetConstants.ACTION_CONFIRM, operator,
                ExpenseBudgetSupport.truncate(reason,
                        ExpenseBudgetConstants.STATUS_LOG_REASON_MAX_LEN));
        auditTrail.logStatus(companyId, BUDGET_BIZ, budget.getId(), StatusLog.DIM_BUSINESS,
                budget.getBudgetStatus(), budget.getBudgetStatus(),
                ExpenseBudgetConstants.ACTION_ADJUSTMENT_APPLY, operator,
                ExpenseBudgetSupport.truncate("预算调整单 " + current.getAdjustmentNo()
                        + " " + type + " " + ExpenseBudgetSupport.decimal(amount),
                        ExpenseBudgetConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    private void confirmTransfer(ExpenseBudgetAdjustment current, OperatorContext operator,
                                 String reason, LocalDateTime now, BigDecimal amount,
                                 Long companyId, String idempotencyKey, String fingerprint) {
        Long sourceId = current.getSourceBudgetId();
        Long targetId = current.getTargetBudgetId();
        if (sourceId == null || sourceId <= 0L) {
            throw new ServiceException("调出预算ID不能为空");
        }
        if (targetId == null || targetId <= 0L) {
            throw new ServiceException("调入预算ID不能为空");
        }
        if (sourceId.equals(targetId)) {
            throw new ServiceException("调出预算与调入预算不能相同");
        }
        // 固定按预算 ID 升序加锁，避免双向调拨并发死锁
        boolean sourceFirst = sourceId < targetId;
        ExpenseBudget firstBudget = budgetMapper.lockById(sourceFirst ? sourceId : targetId);
        ExpenseBudget secondBudget = budgetMapper.lockById(sourceFirst ? targetId : sourceId);
        ExpenseBudget source = sourceFirst ? firstBudget : secondBudget;
        ExpenseBudget target = sourceFirst ? secondBudget : firstBudget;
        if (source == null || target == null
                || !companyId.equals(source.getCompanyId())
                || !companyId.equals(target.getCompanyId())) {
            throw new ServiceException("调出或调入预算不存在");
        }
        assertAdjustmentAllowed(source);
        assertAdjustmentAllowed(target);
        assertCurrencyMatch(current, source);
        assertCurrencyMatch(current, target);

        BigDecimal sourceBudgetAmount = ExpenseBudgetSupport.scaled(source.getBudgetAmount());
        BigDecimal sourceAdjustedOld = ExpenseBudgetSupport.scaled(source.getAdjustedAmount());
        BigDecimal sourceConsumedOld = ExpenseBudgetSupport.scaled(source.getConsumedAmount());
        BigDecimal sourceActualOld = ExpenseBudgetSupport.scaled(source.getActualAmount());
        BigDecimal sourceAdjustedNew = sourceAdjustedOld.subtract(amount);
        BigDecimal sourceAvailableNew = ExpenseBudgetSupport.available(sourceBudgetAmount,
                sourceAdjustedNew, sourceConsumedOld);
        if (sourceAvailableNew.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("调出预算可用金额不足：当前可用 "
                    + ExpenseBudgetSupport.decimal(ExpenseBudgetSupport.available(sourceBudgetAmount,
                    sourceAdjustedOld, sourceConsumedOld)) + "，本次调出 "
                    + ExpenseBudgetSupport.decimal(amount));
        }
        BigDecimal targetBudgetAmount = ExpenseBudgetSupport.scaled(target.getBudgetAmount());
        BigDecimal targetAdjustedOld = ExpenseBudgetSupport.scaled(target.getAdjustedAmount());
        BigDecimal targetConsumedOld = ExpenseBudgetSupport.scaled(target.getConsumedAmount());
        BigDecimal targetActualOld = ExpenseBudgetSupport.scaled(target.getActualAmount());
        BigDecimal targetAdjustedNew = targetAdjustedOld.add(amount);
        BigDecimal targetAvailableNew = ExpenseBudgetSupport.available(targetBudgetAmount,
                targetAdjustedNew, targetConsumedOld);

        markConfirmed(current, operator, now);
        ExpenseBudgetSupport.updateBalances(budgetMapper, source, sourceAdjustedNew,
                sourceConsumedOld, sourceActualOld, sourceAvailableNew, operator.getOperatorId(),
                now);
        ExpenseBudgetSupport.updateBalances(budgetMapper, target, targetAdjustedNew,
                targetConsumedOld, targetActualOld, targetAvailableNew, operator.getOperatorId(),
                now);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                ExpenseBudgetConstants.ADJUSTMENT_STATUS_DRAFT,
                ExpenseBudgetConstants.ADJUSTMENT_STATUS_CONFIRMED,
                ExpenseBudgetConstants.ACTION_CONFIRM, operator,
                ExpenseBudgetSupport.truncate(reason,
                        ExpenseBudgetConstants.STATUS_LOG_REASON_MAX_LEN));
        auditTrail.logStatus(companyId, BUDGET_BIZ, source.getId(), StatusLog.DIM_BUSINESS,
                source.getBudgetStatus(), source.getBudgetStatus(),
                ExpenseBudgetConstants.ACTION_ADJUSTMENT_APPLY, operator,
                ExpenseBudgetSupport.truncate("预算调出（调整单 " + current.getAdjustmentNo()
                        + "）：" + ExpenseBudgetSupport.decimal(amount),
                        ExpenseBudgetConstants.STATUS_LOG_REASON_MAX_LEN));
        auditTrail.logStatus(companyId, BUDGET_BIZ, target.getId(), StatusLog.DIM_BUSINESS,
                target.getBudgetStatus(), target.getBudgetStatus(),
                ExpenseBudgetConstants.ACTION_ADJUSTMENT_APPLY, operator,
                ExpenseBudgetSupport.truncate("预算调入（调整单 " + current.getAdjustmentNo()
                        + "）：" + ExpenseBudgetSupport.decimal(amount),
                        ExpenseBudgetConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    private void markConfirmed(ExpenseBudgetAdjustment current, OperatorContext operator,
                               LocalDateTime now) {
        int rows = adjustmentMapper.update(null, Wrappers.<ExpenseBudgetAdjustment>lambdaUpdate()
                .set(ExpenseBudgetAdjustment::getAdjustmentStatus,
                        ExpenseBudgetConstants.ADJUSTMENT_STATUS_CONFIRMED)
                .set(ExpenseBudgetAdjustment::getReviewedBy, operator.getOperatorId())
                .set(ExpenseBudgetAdjustment::getReviewedAt, now)
                .eq(ExpenseBudgetAdjustment::getId, current.getId())
                .eq(ExpenseBudgetAdjustment::getCompanyId, current.getCompanyId())
                .eq(ExpenseBudgetAdjustment::getAdjustmentStatus,
                        ExpenseBudgetConstants.ADJUSTMENT_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
    }

    private static void assertAdjustmentAllowed(ExpenseBudget budget) {
        if (!ExpenseBudgetConstants.isAdjustmentAllowedStatus(budget.getBudgetStatus())) {
            throw new ServiceException("预算已关闭(CLOSED)，不允许调整");
        }
    }

    private static void assertCurrencyMatch(ExpenseBudgetAdjustment adjustment, ExpenseBudget budget) {
        if (!java.util.Objects.equals(adjustment.getCurrencyCode(),
                ExpenseBudgetSupport.upperOrNull(budget.getCurrencyCode()))) {
            throw new ServiceException("调整币种与预算币种不一致");
        }
    }
}
