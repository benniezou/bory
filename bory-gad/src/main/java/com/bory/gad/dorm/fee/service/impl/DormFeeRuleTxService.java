package com.bory.gad.dorm.fee.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.fee.constants.DormFeeConstants;
import com.bory.gad.dorm.fee.domain.DormFeeRule;
import com.bory.gad.dorm.fee.mapper.DormFeeRuleMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 宿舍收费标准写事务：统一落库、CAS 条件更新、状态审计日志（业务类型 GAD_DORM_FEE_RULE）与幂等记录。
 *
 * <p>说明：gad_status_log.business_type 未登记收费标准专用业务类型枚举（gad_business_history 亦无对应类型），
 * 因此收费标准只写 gad_status_log 审计（GAD_DORM_FEE_RULE + businessId=ruleId），不写业务变更历史。
 */
@Service
public class DormFeeRuleTxService {

    private static final String BIZ = DormFeeConstants.BIZ_FEE_RULE;

    private static final String LABEL = "宿舍收费标准";

    private final DormFeeRuleMapper ruleMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public DormFeeRuleTxService(DormFeeRuleMapper ruleMapper,
                                AuditTrail auditTrail,
                                IdempotencyGuard idempotencyGuard) {
        this.ruleMapper = ruleMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ------------------------------------------------------------ 新建（初始 DRAFT）

    @Transactional(rollbackFor = Exception.class)
    public Long create(DormFeeRule rule, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        rule.setId(null);
        rule.setStatus(DormFeeConstants.RULE_STATUS_DRAFT);
        rule.setCreatedBy(operator.getOperatorId());
        rule.setCreatedAt(now);
        rule.setUpdatedAt(now);
        try {
            ruleMapper.insert(rule);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("收费规则编码已存在");
        }
        auditTrail.logStatus(rule.getCompanyId(), BIZ, rule.getId(), StatusLog.DIM_BUSINESS,
                null, DormFeeConstants.RULE_STATUS_DRAFT, DormFeeConstants.ACTION_CREATE, operator,
                DormFeeSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, rule.getId(),
                rule.getCompanyId(), operator.getOperatorId());
        return rule.getId();
    }

    // ------------------------------------------------------------ 编辑（仅 DRAFT）

    @Transactional(rollbackFor = Exception.class)
    public void update(DormFeeRule current, DormFeeRule patch, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = ruleMapper.update(null, Wrappers.<DormFeeRule>lambdaUpdate()
                .set(DormFeeRule::getRuleName, patch.getRuleName())
                .set(DormFeeRule::getFeeType, patch.getFeeType())
                .set(DormFeeRule::getBuildingId, patch.getBuildingId())
                .set(DormFeeRule::getRoomTypeId, patch.getRoomTypeId())
                .set(DormFeeRule::getRoomId, patch.getRoomId())
                .set(DormFeeRule::getChargeMethod, patch.getChargeMethod())
                .set(DormFeeRule::getUnitPrice, patch.getUnitPrice())
                .set(DormFeeRule::getUnitCode, patch.getUnitCode())
                .set(DormFeeRule::getCurrencyCode, patch.getCurrencyCode())
                .set(DormFeeRule::getEffectiveFrom, patch.getEffectiveFrom())
                .set(DormFeeRule::getEffectiveTo, patch.getEffectiveTo())
                .set(DormFeeRule::getRemark, patch.getRemark())
                .set(DormFeeRule::getUpdatedAt, now)
                .eq(DormFeeRule::getId, current.getId())
                .eq(DormFeeRule::getCompanyId, current.getCompanyId())
                .eq(DormFeeRule::getStatus, DormFeeConstants.RULE_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), DormFeeConstants.ACTION_UPDATE, operator,
                DormFeeSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 状态流转（DRAFT→ACTIVE / ACTIVE→INACTIVE / INACTIVE→ACTIVE）

    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(DormFeeRule current, String targetStatus, String reason, OperatorContext operator,
                             String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = ruleMapper.update(null, Wrappers.<DormFeeRule>lambdaUpdate()
                .set(DormFeeRule::getStatus, targetStatus)
                .set(DormFeeRule::getUpdatedAt, now)
                .eq(DormFeeRule::getId, current.getId())
                .eq(DormFeeRule::getCompanyId, current.getCompanyId())
                .eq(DormFeeRule::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), targetStatus, DormFeeConstants.ACTION_STATUS_CHANGE, operator,
                DormFeeSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
