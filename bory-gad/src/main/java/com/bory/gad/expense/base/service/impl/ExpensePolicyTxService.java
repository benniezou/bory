package com.bory.gad.expense.base.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.expense.base.constants.ExpenseBaseConstants;
import com.bory.gad.expense.base.domain.ExpensePolicy;
import com.bory.gad.expense.base.mapper.ExpensePolicyMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 行政费用政策写事务：落库、CAS 条件更新、状态审计（GAD_EXPENSE_POLICY）与幂等记录。 */
@Service
public class ExpensePolicyTxService {

    private static final String BIZ = ExpenseBaseConstants.BIZ_POLICY;

    private static final String LABEL = "行政费用政策";

    private final ExpensePolicyMapper policyMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ExpensePolicyTxService(ExpensePolicyMapper policyMapper,
                                  AuditTrail auditTrail,
                                  IdempotencyGuard idempotencyGuard) {
        this.policyMapper = policyMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ExpensePolicy policy, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        policy.setId(null);
        policy.setCreatedBy(operator.getOperatorId());
        policy.setCreatedAt(now);
        policy.setUpdatedAt(now);
        try {
            policyMapper.insert(policy);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("费用政策编码及版本已存在");
        }
        auditTrail.logStatus(policy.getCompanyId(), BIZ, policy.getId(), StatusLog.DIM_BUSINESS,
                null, policy.getPolicyStatus(), ExpenseBaseConstants.ACTION_CREATE, operator,
                ExpenseBaseSupport.truncate(reason, ExpenseBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, policy.getId(),
                policy.getCompanyId(), operator.getOperatorId());
        return policy.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ExpensePolicy current, ExpensePolicy patch, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = policyMapper.update(null, Wrappers.<ExpensePolicy>lambdaUpdate()
                .set(ExpensePolicy::getPolicyName, patch.getPolicyName())
                .set(ExpensePolicy::getCategoryId, patch.getCategoryId())
                .set(ExpensePolicy::getSourceDomain, patch.getSourceDomain())
                .set(ExpensePolicy::getMaxAmount, patch.getMaxAmount())
                .set(ExpensePolicy::getCurrencyCode, patch.getCurrencyCode())
                .set(ExpensePolicy::getRequiresInvoice, patch.getRequiresInvoice())
                .set(ExpensePolicy::getRequiresReview, patch.getRequiresReview())
                .set(ExpensePolicy::getAllowOverBudget, patch.getAllowOverBudget())
                .set(ExpensePolicy::getEffectiveFrom, patch.getEffectiveFrom())
                .set(ExpensePolicy::getEffectiveTo, patch.getEffectiveTo())
                .set(ExpensePolicy::getPolicyDescription, patch.getPolicyDescription())
                .set(ExpensePolicy::getUpdatedAt, now)
                .eq(ExpensePolicy::getId, current.getId())
                .eq(ExpensePolicy::getCompanyId, current.getCompanyId())
                .eq(ExpensePolicy::getPolicyStatus, ExpenseBaseConstants.POLICY_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getPolicyStatus(), current.getPolicyStatus(),
                ExpenseBaseConstants.ACTION_UPDATE, operator,
                ExpenseBaseSupport.truncate(reason, ExpenseBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(ExpensePolicy current, String targetStatus, String reason,
                             OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = policyMapper.update(null, Wrappers.<ExpensePolicy>lambdaUpdate()
                .set(ExpensePolicy::getPolicyStatus, targetStatus)
                .set(ExpensePolicy::getUpdatedAt, now)
                .eq(ExpensePolicy::getId, current.getId())
                .eq(ExpensePolicy::getCompanyId, current.getCompanyId())
                .eq(ExpensePolicy::getPolicyStatus, current.getPolicyStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getPolicyStatus(), targetStatus, ExpenseBaseConstants.ACTION_STATUS_CHANGE,
                operator,
                ExpenseBaseSupport.truncate(reason, ExpenseBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public Long newVersion(ExpensePolicy current, ExpensePolicy newPolicy, String reason,
                           OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        newPolicy.setId(null);
        newPolicy.setCreatedBy(operator.getOperatorId());
        newPolicy.setCreatedAt(now);
        newPolicy.setUpdatedAt(now);
        try {
            policyMapper.insert(newPolicy);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("费用政策版本已存在");
        }
        auditTrail.logStatus(newPolicy.getCompanyId(), BIZ, newPolicy.getId(), StatusLog.DIM_BUSINESS,
                null, ExpenseBaseConstants.POLICY_STATUS_DRAFT,
                ExpenseBaseConstants.ACTION_NEW_VERSION, operator,
                ExpenseBaseSupport.truncate(reason, ExpenseBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, newPolicy.getId(),
                newPolicy.getCompanyId(), operator.getOperatorId());
        return newPolicy.getId();
    }
}
