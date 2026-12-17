package com.bory.gad.canteen.meal.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.canteen.meal.constants.CanteenMealConstants;
import com.bory.gad.canteen.meal.domain.CanteenSubsidyRule;
import com.bory.gad.canteen.meal.mapper.CanteenSubsidyRuleMapper;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 餐饮补贴标准写事务（补贴标准无业务历史枚举，审计日志 + 幂等记录留痕）。
 */
@Service
public class CanteenSubsidyRuleTxService {

    private static final String BIZ = CanteenMealConstants.BIZ_SUBSIDY_RULE;

    private static final String LABEL = "补贴标准";

    private final CanteenSubsidyRuleMapper ruleMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public CanteenSubsidyRuleTxService(CanteenSubsidyRuleMapper ruleMapper, AuditTrail auditTrail,
                                       IdempotencyGuard idempotencyGuard) {
        this.ruleMapper = ruleMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(CanteenSubsidyRule rule, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        rule.setCreatedAt(now);
        rule.setUpdatedAt(now);
        try {
            ruleMapper.insert(rule);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("补贴标准编码已存在");
        }
        auditTrail.logStatus(rule.getCompanyId(), BIZ, rule.getId(), StatusLog.DIM_BUSINESS, null,
                rule.getStatus(), CanteenMealConstants.ACTION_CREATE, operator,
                CanteenMealSupport.truncate(reason, CanteenMealConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, rule.getId(), rule.getCompanyId(),
                operator.getOperatorId());
        return rule.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(CanteenSubsidyRule current, CanteenSubsidyRule patch, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = ruleMapper.update(null, Wrappers.<CanteenSubsidyRule>lambdaUpdate()
                .set(CanteenSubsidyRule::getSubsidyName, patch.getSubsidyName())
                .set(CanteenSubsidyRule::getEmployeeType, patch.getEmployeeType())
                .set(CanteenSubsidyRule::getDepartmentId, patch.getDepartmentId())
                .set(CanteenSubsidyRule::getMealPeriodId, patch.getMealPeriodId())
                .set(CanteenSubsidyRule::getSubsidyMethod, patch.getSubsidyMethod())
                .set(CanteenSubsidyRule::getSubsidyAmount, patch.getSubsidyAmount())
                .set(CanteenSubsidyRule::getSubsidyRate, patch.getSubsidyRate())
                .set(CanteenSubsidyRule::getMaxSubsidyAmount, patch.getMaxSubsidyAmount())
                .set(CanteenSubsidyRule::getCurrencyCode, patch.getCurrencyCode())
                .set(CanteenSubsidyRule::getEffectiveFrom, patch.getEffectiveFrom())
                .set(CanteenSubsidyRule::getEffectiveTo, patch.getEffectiveTo())
                .set(CanteenSubsidyRule::getUpdatedAt, LocalDateTime.now())
                .eq(CanteenSubsidyRule::getId, current.getId())
                .eq(CanteenSubsidyRule::getCompanyId, current.getCompanyId())
                .eq(CanteenSubsidyRule::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), CanteenMealConstants.ACTION_UPDATE, operator,
                CanteenMealSupport.truncate(reason, CanteenMealConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(CanteenSubsidyRule current, String targetStatus, String reason,
                           OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = ruleMapper.update(null, Wrappers.<CanteenSubsidyRule>lambdaUpdate()
                .set(CanteenSubsidyRule::getStatus, targetStatus)
                .set(CanteenSubsidyRule::getUpdatedAt, LocalDateTime.now())
                .eq(CanteenSubsidyRule::getId, current.getId())
                .eq(CanteenSubsidyRule::getCompanyId, current.getCompanyId())
                .eq(CanteenSubsidyRule::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), targetStatus, CanteenMealConstants.ACTION_STATUS, operator,
                CanteenMealSupport.truncate(reason, CanteenMealConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
