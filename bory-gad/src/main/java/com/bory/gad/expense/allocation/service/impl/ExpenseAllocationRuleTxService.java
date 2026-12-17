package com.bory.gad.expense.allocation.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.expense.allocation.constants.ExpenseAllocationConstants;
import com.bory.gad.expense.allocation.domain.ExpenseAllocationRule;
import com.bory.gad.expense.allocation.mapper.ExpenseAllocationRuleMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 费用分摊规则写事务：落库、CAS 条件更新、状态审计（GAD_EXPENSE_ALLOCATION_RULE）与幂等记录。 */
@Service
public class ExpenseAllocationRuleTxService {

    private static final String BIZ = ExpenseAllocationConstants.BIZ_ALLOCATION_RULE;

    private static final String LABEL = "费用分摊规则";

    private final ExpenseAllocationRuleMapper ruleMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ExpenseAllocationRuleTxService(ExpenseAllocationRuleMapper ruleMapper,
                                          AuditTrail auditTrail,
                                          IdempotencyGuard idempotencyGuard) {
        this.ruleMapper = ruleMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ExpenseAllocationRule rule, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        rule.setId(null);
        rule.setCreatedBy(operator.getOperatorId());
        rule.setCreatedAt(now);
        rule.setUpdatedAt(now);
        try {
            ruleMapper.insert(rule);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("费用分摊规则编码及版本已存在");
        }
        auditTrail.logStatus(rule.getCompanyId(), BIZ, rule.getId(), StatusLog.DIM_BUSINESS,
                null, rule.getRuleStatus(), ExpenseAllocationConstants.ACTION_CREATE, operator,
                ExpenseAllocationSupport.truncate(reason,
                        ExpenseAllocationConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, rule.getId(),
                rule.getCompanyId(), operator.getOperatorId());
        return rule.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ExpenseAllocationRule current, ExpenseAllocationRule patch, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = ruleMapper.update(null, Wrappers.<ExpenseAllocationRule>lambdaUpdate()
                .set(ExpenseAllocationRule::getRuleName, patch.getRuleName())
                .set(ExpenseAllocationRule::getRuleType, patch.getRuleType())
                .set(ExpenseAllocationRule::getSourceDomain, patch.getSourceDomain())
                .set(ExpenseAllocationRule::getExpenseCategoryId, patch.getExpenseCategoryId())
                .set(ExpenseAllocationRule::getAllocationBasis, patch.getAllocationBasis())
                .set(ExpenseAllocationRule::getRuleConfig, patch.getRuleConfig())
                .set(ExpenseAllocationRule::getEffectiveFrom, patch.getEffectiveFrom())
                .set(ExpenseAllocationRule::getEffectiveTo, patch.getEffectiveTo())
                .set(ExpenseAllocationRule::getUpdatedAt, now)
                .eq(ExpenseAllocationRule::getId, current.getId())
                .eq(ExpenseAllocationRule::getCompanyId, current.getCompanyId())
                .eq(ExpenseAllocationRule::getRuleStatus,
                        ExpenseAllocationConstants.RULE_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getRuleStatus(), current.getRuleStatus(),
                ExpenseAllocationConstants.ACTION_UPDATE, operator,
                ExpenseAllocationSupport.truncate(reason,
                        ExpenseAllocationConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(ExpenseAllocationRule current, String targetStatus, String reason,
                             OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = ruleMapper.update(null, Wrappers.<ExpenseAllocationRule>lambdaUpdate()
                .set(ExpenseAllocationRule::getRuleStatus, targetStatus)
                .set(ExpenseAllocationRule::getUpdatedAt, now)
                .eq(ExpenseAllocationRule::getId, current.getId())
                .eq(ExpenseAllocationRule::getCompanyId, current.getCompanyId())
                .eq(ExpenseAllocationRule::getRuleStatus, current.getRuleStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getRuleStatus(), targetStatus,
                ExpenseAllocationConstants.ACTION_STATUS_CHANGE, operator,
                ExpenseAllocationSupport.truncate(reason,
                        ExpenseAllocationConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createVersion(ExpenseAllocationRule newRule, String reason,
                              OperatorContext operator, String idempotencyKey,
                              String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        newRule.setId(null);
        newRule.setCreatedBy(operator.getOperatorId());
        newRule.setCreatedAt(now);
        newRule.setUpdatedAt(now);
        try {
            ruleMapper.insert(newRule);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("费用分摊规则版本已存在");
        }
        auditTrail.logStatus(newRule.getCompanyId(), BIZ, newRule.getId(), StatusLog.DIM_BUSINESS,
                null, ExpenseAllocationConstants.RULE_STATUS_DRAFT,
                ExpenseAllocationConstants.ACTION_NEW_VERSION, operator,
                ExpenseAllocationSupport.truncate(reason,
                        ExpenseAllocationConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, newRule.getId(),
                newRule.getCompanyId(), operator.getOperatorId());
        return newRule.getId();
    }
}
