package com.bory.gad.canteen.base.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.CanteenEligibilityRule;
import com.bory.gad.canteen.base.mapper.CanteenEligibilityRuleMapper;
import com.bory.gad.canteen.base.service.ICanteenBusinessHistoryService;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 员工就餐资格规则写事务。 */
@Service
public class CanteenEligibilityRuleTxService {

    private static final String BIZ = CanteenBaseConstants.BIZ_ELIGIBILITY_RULE;

    private static final String LABEL = "资格规则";

    private final CanteenEligibilityRuleMapper ruleMapper;

    private final ICanteenBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public CanteenEligibilityRuleTxService(CanteenEligibilityRuleMapper ruleMapper,
                                           ICanteenBusinessHistoryService businessHistoryService,
                                           AuditTrail auditTrail,
                                           IdempotencyGuard idempotencyGuard) {
        this.ruleMapper = ruleMapper;
        this.businessHistoryService = businessHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(CanteenEligibilityRule rule, String afterJson, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        rule.setCreatedAt(now);
        rule.setUpdatedAt(now);
        try {
            ruleMapper.insert(rule);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("资格规则编码已存在");
        }
        businessHistoryService.record(rule.getCompanyId(), CanteenBaseConstants.HISTORY_ELIGIBILITY,
                rule.getId(), CanteenBaseConstants.HISTORY_CHANGE_CREATE, null, afterJson, reason,
                operator.getOperatorId());
        auditTrail.logStatus(rule.getCompanyId(), BIZ, rule.getId(), StatusLog.DIM_BUSINESS,
                null, rule.getStatus(), CanteenBaseConstants.ACTION_CREATE, operator,
                CanteenSupport.truncate(reason, CanteenBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, rule.getId(),
                rule.getCompanyId(), operator.getOperatorId());
        return rule.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(CanteenEligibilityRule current, CanteenEligibilityRule patch, String beforeJson,
                       String afterJson, String reason, OperatorContext operator, String idempotencyKey,
                       String fingerprint) {
        int rows = ruleMapper.update(null, Wrappers.<CanteenEligibilityRule>lambdaUpdate()
                .set(CanteenEligibilityRule::getRuleName, patch.getRuleName())
                .set(CanteenEligibilityRule::getEmployeeType, patch.getEmployeeType())
                .set(CanteenEligibilityRule::getDepartmentId, patch.getDepartmentId())
                .set(CanteenEligibilityRule::getMealPeriodId, patch.getMealPeriodId())
                .set(CanteenEligibilityRule::getCanteenId, patch.getCanteenId())
                .set(CanteenEligibilityRule::getDailyLimit, patch.getDailyLimit())
                .set(CanteenEligibilityRule::getEffectiveFrom, patch.getEffectiveFrom())
                .set(CanteenEligibilityRule::getEffectiveTo, patch.getEffectiveTo())
                .set(CanteenEligibilityRule::getRemark, patch.getRemark())
                .set(CanteenEligibilityRule::getUpdatedAt, LocalDateTime.now())
                .eq(CanteenEligibilityRule::getId, current.getId())
                .eq(CanteenEligibilityRule::getCompanyId, current.getCompanyId())
                .eq(CanteenEligibilityRule::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        businessHistoryService.record(current.getCompanyId(), CanteenBaseConstants.HISTORY_ELIGIBILITY,
                current.getId(), CanteenBaseConstants.HISTORY_CHANGE_UPDATE, beforeJson, afterJson, reason,
                operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), CanteenBaseConstants.ACTION_UPDATE, operator,
                CanteenSupport.truncate(reason, CanteenBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(CanteenEligibilityRule current, String targetStatus, String beforeJson,
                           String afterJson, String reason, OperatorContext operator, String idempotencyKey,
                           String fingerprint) {
        int rows = ruleMapper.update(null, Wrappers.<CanteenEligibilityRule>lambdaUpdate()
                .set(CanteenEligibilityRule::getStatus, targetStatus)
                .set(CanteenEligibilityRule::getUpdatedAt, LocalDateTime.now())
                .eq(CanteenEligibilityRule::getId, current.getId())
                .eq(CanteenEligibilityRule::getCompanyId, current.getCompanyId())
                .eq(CanteenEligibilityRule::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        businessHistoryService.record(current.getCompanyId(), CanteenBaseConstants.HISTORY_ELIGIBILITY,
                current.getId(), CanteenBaseConstants.HISTORY_CHANGE_STATUS, beforeJson, afterJson, reason,
                operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), targetStatus, CanteenBaseConstants.ACTION_STATUS, operator,
                CanteenSupport.truncate(reason, CanteenBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
