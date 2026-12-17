package com.bory.gad.expense.base.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.expense.base.constants.ExpenseBaseConstants;
import com.bory.gad.expense.base.domain.ExpenseBudgetPeriod;
import com.bory.gad.expense.base.mapper.ExpenseBudgetPeriodMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 行政费用预算期间写事务：落库、CAS 条件更新、状态审计（GAD_EXPENSE_BUDGET_PERIOD）与幂等记录。 */
@Service
public class ExpenseBudgetPeriodTxService {

    private static final String BIZ = ExpenseBaseConstants.BIZ_BUDGET_PERIOD;

    private static final String LABEL = "行政费用预算期间";

    private final ExpenseBudgetPeriodMapper periodMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ExpenseBudgetPeriodTxService(ExpenseBudgetPeriodMapper periodMapper,
                                        AuditTrail auditTrail,
                                        IdempotencyGuard idempotencyGuard) {
        this.periodMapper = periodMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ExpenseBudgetPeriod period, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        period.setId(null);
        period.setCreatedBy(operator.getOperatorId());
        period.setCreatedAt(now);
        period.setUpdatedAt(now);
        try {
            periodMapper.insert(period);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("预算期间编码已存在");
        }
        auditTrail.logStatus(period.getCompanyId(), BIZ, period.getId(), StatusLog.DIM_BUSINESS,
                null, period.getPeriodStatus(), ExpenseBaseConstants.ACTION_CREATE, operator,
                ExpenseBaseSupport.truncate(reason, ExpenseBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, period.getId(),
                period.getCompanyId(), operator.getOperatorId());
        return period.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ExpenseBudgetPeriod current, ExpenseBudgetPeriod patch, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = periodMapper.update(null, Wrappers.<ExpenseBudgetPeriod>lambdaUpdate()
                .set(ExpenseBudgetPeriod::getPeriodName, patch.getPeriodName())
                .set(ExpenseBudgetPeriod::getPeriodType, patch.getPeriodType())
                .set(ExpenseBudgetPeriod::getStartDate, patch.getStartDate())
                .set(ExpenseBudgetPeriod::getEndDate, patch.getEndDate())
                .set(ExpenseBudgetPeriod::getUpdatedAt, now)
                .eq(ExpenseBudgetPeriod::getId, current.getId())
                .eq(ExpenseBudgetPeriod::getCompanyId, current.getCompanyId())
                .eq(ExpenseBudgetPeriod::getPeriodStatus,
                        ExpenseBaseConstants.PERIOD_STATUS_OPEN));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getPeriodStatus(), current.getPeriodStatus(),
                ExpenseBaseConstants.ACTION_UPDATE, operator,
                ExpenseBaseSupport.truncate(reason, ExpenseBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(ExpenseBudgetPeriod current, String targetStatus, String reason,
                             OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = periodMapper.update(null, Wrappers.<ExpenseBudgetPeriod>lambdaUpdate()
                .set(ExpenseBudgetPeriod::getPeriodStatus, targetStatus)
                .set(ExpenseBudgetPeriod::getUpdatedAt, now)
                .eq(ExpenseBudgetPeriod::getId, current.getId())
                .eq(ExpenseBudgetPeriod::getCompanyId, current.getCompanyId())
                .eq(ExpenseBudgetPeriod::getPeriodStatus, current.getPeriodStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getPeriodStatus(), targetStatus,
                ExpenseBaseConstants.ACTION_STATUS_CHANGE, operator,
                ExpenseBaseSupport.truncate(reason, ExpenseBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
