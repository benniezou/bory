package com.bory.gad.resource.category.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.resource.category.constants.ResourceRuleConstants;
import com.bory.gad.resource.category.domain.ResourceCategoryRule;
import com.bory.gad.resource.category.domain.ResourceCategoryRuleHistory;
import com.bory.gad.resource.category.mapper.ResourceCategoryRuleHistoryMapper;
import com.bory.gad.resource.category.mapper.ResourceCategoryRuleMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 分类业务规则写事务：规则版本推进、变更历史落库、状态审计与幂等键同事务。
 */
@Service
public class ResourceCategoryRuleTxService {

    static final String BIZ = ResourceRuleConstants.BIZ_RULE;

    private static final String RULE_LABEL = "GAD办公资源分类业务规则";

    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final ResourceCategoryRuleMapper ruleMapper;

    private final ResourceCategoryRuleHistoryMapper historyMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ResourceCategoryRuleTxService(ResourceCategoryRuleMapper ruleMapper,
                                         ResourceCategoryRuleHistoryMapper historyMapper,
                                         AuditTrail auditTrail,
                                         IdempotencyGuard idempotencyGuard) {
        this.ruleMapper = ruleMapper;
        this.historyMapper = historyMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ResourceCategoryRule rule, ResourceCategoryRuleHistory history,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        rule.setCreatedAt(now);
        rule.setUpdatedAt(now);
        try {
            ruleMapper.insert(rule);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("同一分类下规则编码已存在");
        }
        insertHistory(history, rule.getId(), rule.getCategoryId(), rule.getVersionNo(), operator, now);
        if (rule.getCompanyId() != null) {
            auditTrail.logStatus(rule.getCompanyId(), BIZ, rule.getId(), StatusLog.DIM_BUSINESS,
                    null, rule.getStatus(), ResourceRuleConstants.ACTION_CREATE,
                    operator, truncate(history.getChangeReason()));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, rule.getId(),
                rule.getCompanyId(), operator.getOperatorId());
        return rule.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ResourceCategoryRule current, ResourceCategoryRule patch,
                       ResourceCategoryRuleHistory history, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = ruleMapper.update(null, Wrappers.<ResourceCategoryRule>lambdaUpdate()
                .set(ResourceCategoryRule::getRuleType, patch.getRuleType())
                .set(ResourceCategoryRule::getRuleCode, patch.getRuleCode())
                .set(ResourceCategoryRule::getRuleName, patch.getRuleName())
                .set(ResourceCategoryRule::getScopeType, patch.getScopeType())
                .set(ResourceCategoryRule::getCompanyId, patch.getCompanyId())
                .set(ResourceCategoryRule::getPriorityLevel, patch.getPriorityLevel())
                .set(ResourceCategoryRule::getRuleConfig, patch.getRuleConfig())
                .set(ResourceCategoryRule::getVersionNo, patch.getVersionNo())
                .set(ResourceCategoryRule::getEffectiveFrom, patch.getEffectiveFrom())
                .set(ResourceCategoryRule::getEffectiveTo, patch.getEffectiveTo())
                .set(ResourceCategoryRule::getUpdatedBy, operator.getOperatorId())
                .set(ResourceCategoryRule::getUpdatedAt, now)
                .eq(ResourceCategoryRule::getId, current.getId())
                .eq(ResourceCategoryRule::getVersionNo, current.getVersionNo())
                .eq(ResourceCategoryRule::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, RULE_LABEL);
        insertHistory(history, current.getId(), patch.getCategoryId(), patch.getVersionNo(), operator, now);
        Long auditCompanyId = patch.getCompanyId() != null ? patch.getCompanyId() : current.getCompanyId();
        if (auditCompanyId != null) {
            auditTrail.logStatus(auditCompanyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                    current.getStatus(), current.getStatus(), ResourceRuleConstants.ACTION_UPDATE,
                    operator, truncate(history.getChangeReason()));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), auditCompanyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(ResourceCategoryRule current, ResourceCategoryRule patch,
                           ResourceCategoryRuleHistory history, String actionCode,
                           OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = ruleMapper.update(null, Wrappers.<ResourceCategoryRule>lambdaUpdate()
                .set(ResourceCategoryRule::getStatus, patch.getStatus())
                .set(ResourceCategoryRule::getVersionNo, patch.getVersionNo())
                .set(ResourceCategoryRule::getUpdatedBy, operator.getOperatorId())
                .set(ResourceCategoryRule::getUpdatedAt, now)
                .eq(ResourceCategoryRule::getId, current.getId())
                .eq(ResourceCategoryRule::getVersionNo, current.getVersionNo())
                .eq(ResourceCategoryRule::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, RULE_LABEL);
        insertHistory(history, current.getId(), current.getCategoryId(), patch.getVersionNo(), operator, now);
        if (current.getCompanyId() != null) {
            auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                    current.getStatus(), patch.getStatus(), actionCode, operator,
                    truncate(history.getChangeReason()));
        }
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    private void insertHistory(ResourceCategoryRuleHistory history, Long ruleId, Long categoryId,
                               Integer versionNo, OperatorContext operator, LocalDateTime now) {
        history.setId(null);
        history.setRuleId(ruleId);
        history.setCategoryId(categoryId);
        history.setVersionNo(versionNo);
        history.setOperatorId(operator.getOperatorId());
        history.setOperatedAt(now);
        history.setCreatedAt(now);
        if (history.getReviewerId() != null && history.getReviewedAt() == null) {
            history.setReviewedAt(now);
        }
        historyMapper.insert(history);
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
