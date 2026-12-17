package com.bory.gad.expense.budget.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.expense.budget.constants.ExpenseBudgetConstants;
import com.bory.gad.expense.budget.domain.ExpenseBudget;
import com.bory.gad.expense.budget.domain.ExpenseBudgetTransaction;
import com.bory.gad.expense.budget.mapper.ExpenseBudgetMapper;
import com.bory.gad.expense.budget.mapper.ExpenseBudgetTransactionMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 预算流水写事务：按预算 ID 行锁(lockById SELECT ... FOR UPDATE)串行化余额变更，按类型计算新余额后以旧值
 * 做 CAS 条件更新，再落流水（GAD_EXPENSE_BUDGET_TRANSACTION 发号，唯一键冲突翻译为业务异常）并写审计。
 *
 * <p>类型效果：RESERVE consumed+；RELEASE consumed-（不低于 0）；ACTUAL actual+（统计口径，不影响可用）；
 * ADJUSTMENT adjusted+；REVERSAL consumed-（冲销占用，不低于 0）。BLOCK 模式新可用金额不得为负；
 * WARNING 模式允许为负并在流水备注标记超支预警；NONE 模式直接放行。
 */
@Service
public class ExpenseBudgetTransactionTxService {

    private static final String BIZ = ExpenseBudgetConstants.BIZ_BUDGET_TRANSACTION;

    private static final String BUDGET_BIZ = ExpenseBudgetConstants.BIZ_BUDGET;

    private static final String LABEL = "行政费用预算";

    private final ExpenseBudgetTransactionMapper transactionMapper;

    private final ExpenseBudgetMapper budgetMapper;

    private final AuditTrail auditTrail;

    private final BusinessNumberGenerator numberGenerator;

    public ExpenseBudgetTransactionTxService(ExpenseBudgetTransactionMapper transactionMapper,
                                             ExpenseBudgetMapper budgetMapper,
                                             AuditTrail auditTrail,
                                             BusinessNumberGenerator numberGenerator) {
        this.transactionMapper = transactionMapper;
        this.budgetMapper = budgetMapper;
        this.auditTrail = auditTrail;
        this.numberGenerator = numberGenerator;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ExpenseBudgetTransaction transaction, OperatorContext operator) {
        LocalDateTime now = LocalDateTime.now();
        ExpenseBudget budget = budgetMapper.lockById(transaction.getBudgetId());
        if (budget == null || !Objects.equals(transaction.getCompanyId(), budget.getCompanyId())) {
            throw new ServiceException("行政费用预算不存在");
        }
        if (!ExpenseBudgetConstants.isTransactionAllowedStatus(budget.getBudgetStatus())) {
            throw new ServiceException("预算当前状态不允许登记流水（仅 ACTIVE/FROZEN 可登记）："
                    + budget.getBudgetStatus());
        }
        if (!Objects.equals(transaction.getCurrencyCode(),
                ExpenseBudgetSupport.upperOrNull(budget.getCurrencyCode()))) {
            throw new ServiceException("流水币种与预算币种不一致");
        }
        BigDecimal amount = ExpenseBudgetSupport.scaled(transaction.getTransactionAmount());
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("流水金额必须大于 0");
        }
        BigDecimal budgetAmount = ExpenseBudgetSupport.scaled(budget.getBudgetAmount());
        BigDecimal adjustedOld = ExpenseBudgetSupport.scaled(budget.getAdjustedAmount());
        BigDecimal consumedOld = ExpenseBudgetSupport.scaled(budget.getConsumedAmount());
        BigDecimal actualOld = ExpenseBudgetSupport.scaled(budget.getActualAmount());
        BigDecimal availableOld = ExpenseBudgetSupport.scaled(budget.getAvailableAmount());

        BigDecimal adjustedNew = adjustedOld;
        BigDecimal consumedNew = consumedOld;
        BigDecimal actualNew = actualOld;
        String type = transaction.getTransactionType();
        if (ExpenseBudgetConstants.TRANSACTION_TYPE_RESERVE.equals(type)) {
            consumedNew = consumedOld.add(amount);
        } else if (ExpenseBudgetConstants.TRANSACTION_TYPE_RELEASE.equals(type)) {
            if (consumedOld.compareTo(amount) < 0) {
                throw new ServiceException("释放金额不能大于预算已占用金额：已占用 "
                        + ExpenseBudgetSupport.decimal(consumedOld) + "，本次释放 "
                        + ExpenseBudgetSupport.decimal(amount));
            }
            consumedNew = consumedOld.subtract(amount);
        } else if (ExpenseBudgetConstants.TRANSACTION_TYPE_ACTUAL.equals(type)) {
            actualNew = actualOld.add(amount);
        } else if (ExpenseBudgetConstants.TRANSACTION_TYPE_ADJUSTMENT.equals(type)) {
            adjustedNew = adjustedOld.add(amount);
        } else if (ExpenseBudgetConstants.TRANSACTION_TYPE_REVERSAL.equals(type)) {
            if (consumedOld.compareTo(amount) < 0) {
                throw new ServiceException("冲销金额不能大于预算已占用金额：已占用 "
                        + ExpenseBudgetSupport.decimal(consumedOld) + "，本次冲销 "
                        + ExpenseBudgetSupport.decimal(amount));
            }
            consumedNew = consumedOld.subtract(amount);
        } else {
            throw new ServiceException("流水类型不正确：" + type);
        }
        BigDecimal availableNew = ExpenseBudgetSupport.available(budgetAmount, adjustedNew,
                consumedNew);
        String controlMode = ExpenseBudgetSupport.upperOrNull(budget.getControlMode());
        if (controlMode == null) {
            controlMode = ExpenseBudgetConstants.CONTROL_MODE_DEFAULT;
        }
        boolean warning = false;
        if (availableNew.compareTo(BigDecimal.ZERO) < 0) {
            if (ExpenseBudgetConstants.CONTROL_MODE_BLOCK.equals(controlMode)) {
                throw new ServiceException("预算可用金额不足（BLOCK 控制模式拒绝超支）：可用 "
                        + ExpenseBudgetSupport.decimal(availableOld) + "，本次金额 "
                        + ExpenseBudgetSupport.decimal(amount));
            }
            if (ExpenseBudgetConstants.CONTROL_MODE_WARNING.equals(controlMode)) {
                warning = true;
            }
        }
        ExpenseBudgetSupport.updateBalances(budgetMapper, budget, adjustedNew, consumedNew,
                actualNew, availableNew, operator.getOperatorId(), now);

        String remark = transaction.getRemark();
        if (warning) {
            remark = ExpenseBudgetSupport.appendWarning(remark, availableNew);
        }
        transaction.setId(null);
        transaction.setTransactionNo(numberGenerator.next(
                ExpenseBudgetConstants.NUMBER_TRANSACTION, null));
        transaction.setRemark(remark);
        if (transaction.getTransactionDate() == null) {
            transaction.setTransactionDate(now);
        }
        transaction.setCreatedAt(now);
        try {
            transactionMapper.insert(transaction);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("预算流水编号或幂等键已存在");
        }
        auditTrail.logStatus(transaction.getCompanyId(), BIZ, transaction.getId(),
                StatusLog.DIM_BUSINESS, null, type, ExpenseBudgetConstants.ACTION_CREATE, operator,
                ExpenseBudgetSupport.truncate("预算流水 " + transaction.getTransactionNo() + " "
                                + type + " " + ExpenseBudgetSupport.decimal(amount) + "（"
                                + transaction.getSourceBusinessType() + "#"
                                + transaction.getSourceBusinessId() + "）",
                        ExpenseBudgetConstants.STATUS_LOG_REASON_MAX_LEN));
        auditTrail.logStatus(transaction.getCompanyId(), BUDGET_BIZ, budget.getId(),
                StatusLog.DIM_BUSINESS, budget.getBudgetStatus(), budget.getBudgetStatus(),
                ExpenseBudgetConstants.ACTION_BALANCE_CHANGE, operator,
                ExpenseBudgetSupport.truncate("预算流水 " + transaction.getTransactionNo() + " "
                                + type + " " + ExpenseBudgetSupport.decimal(amount)
                                + "，可用金额 " + ExpenseBudgetSupport.decimal(availableOld)
                                + " → " + ExpenseBudgetSupport.decimal(availableNew),
                        ExpenseBudgetConstants.STATUS_LOG_REASON_MAX_LEN));
        return transaction.getId();
    }
}
