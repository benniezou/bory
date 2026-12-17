package com.bory.gad.canteen.base.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.CanteenServicePlan;
import com.bory.gad.canteen.base.mapper.CanteenServicePlanMapper;
import com.bory.gad.canteen.base.service.ICanteenBusinessHistoryService;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 员工餐厅供餐计划写事务。 */
@Service
public class CanteenServicePlanTxService {

    private static final String BIZ = CanteenBaseConstants.BIZ_SERVICE_PLAN;

    private static final String LABEL = "供餐计划";

    private final CanteenServicePlanMapper planMapper;

    private final ICanteenBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public CanteenServicePlanTxService(CanteenServicePlanMapper planMapper,
                                       ICanteenBusinessHistoryService businessHistoryService,
                                       AuditTrail auditTrail,
                                       IdempotencyGuard idempotencyGuard,
                                       BusinessNumberGenerator numberGenerator) {
        this.planMapper = planMapper;
        this.businessHistoryService = businessHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(CanteenServicePlan plan, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        plan.setPlanNo(numberGenerator.next(CanteenBaseConstants.BIZ_SERVICE_PLAN, null));
        plan.setCreatedAt(now);
        plan.setUpdatedAt(now);
        String afterJson = CanteenSupport.servicePlanSnapshot(plan);
        try {
            planMapper.insert(plan);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("供餐计划编号或同餐厅同日期同餐次计划已存在");
        }
        businessHistoryService.record(plan.getCompanyId(), CanteenBaseConstants.HISTORY_SERVICE_PLAN,
                plan.getId(), CanteenBaseConstants.HISTORY_CHANGE_CREATE, null, afterJson, reason,
                operator.getOperatorId());
        auditTrail.logStatus(plan.getCompanyId(), BIZ, plan.getId(), StatusLog.DIM_BUSINESS,
                null, plan.getServiceStatus(), CanteenBaseConstants.ACTION_CREATE, operator,
                CanteenSupport.truncate(reason, CanteenBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, plan.getId(),
                plan.getCompanyId(), operator.getOperatorId());
        return plan.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(CanteenServicePlan current, CanteenServicePlan patch, String beforeJson,
                       String afterJson, String reason, OperatorContext operator, String idempotencyKey,
                       String fingerprint) {
        int rows = planMapper.update(null, Wrappers.<CanteenServicePlan>lambdaUpdate()
                .set(CanteenServicePlan::getPlanName, patch.getPlanName())
                .set(CanteenServicePlan::getServiceDate, patch.getServiceDate())
                .set(CanteenServicePlan::getMealPeriodId, patch.getMealPeriodId())
                .set(CanteenServicePlan::getMenuId, patch.getMenuId())
                .set(CanteenServicePlan::getExpectedPeople, patch.getExpectedPeople())
                .set(CanteenServicePlan::getPlannedPortions, patch.getPlannedPortions())
                .set(CanteenServicePlan::getRemark, patch.getRemark())
                .set(CanteenServicePlan::getUpdatedAt, LocalDateTime.now())
                .eq(CanteenServicePlan::getId, current.getId())
                .eq(CanteenServicePlan::getCompanyId, current.getCompanyId())
                .eq(CanteenServicePlan::getServiceStatus, current.getServiceStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        businessHistoryService.record(current.getCompanyId(), CanteenBaseConstants.HISTORY_SERVICE_PLAN,
                current.getId(), CanteenBaseConstants.HISTORY_CHANGE_UPDATE, beforeJson, afterJson, reason,
                operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getServiceStatus(), current.getServiceStatus(),
                CanteenBaseConstants.ACTION_UPDATE, operator,
                CanteenSupport.truncate(reason, CanteenBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(CanteenServicePlan current, CanteenServicePlan patch, String changeType,
                           String auditAction, String beforeJson, String afterJson, String reason,
                           OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = planMapper.update(null, Wrappers.<CanteenServicePlan>lambdaUpdate()
                .set(CanteenServicePlan::getServiceStatus, patch.getServiceStatus())
                .set(patch.getConfirmedBy() != null, CanteenServicePlan::getConfirmedBy,
                        patch.getConfirmedBy())
                .set(patch.getConfirmedAt() != null, CanteenServicePlan::getConfirmedAt,
                        patch.getConfirmedAt())
                .set(patch.getCompletedAt() != null, CanteenServicePlan::getCompletedAt,
                        patch.getCompletedAt())
                .set(patch.getActualPortions() != null, CanteenServicePlan::getActualPortions,
                        patch.getActualPortions())
                .set(CanteenServicePlan::getUpdatedAt, now)
                .eq(CanteenServicePlan::getId, current.getId())
                .eq(CanteenServicePlan::getCompanyId, current.getCompanyId())
                .eq(CanteenServicePlan::getServiceStatus, current.getServiceStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        businessHistoryService.record(current.getCompanyId(),
                CanteenBaseConstants.HISTORY_SERVICE_PLAN, current.getId(), changeType, beforeJson,
                afterJson, reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getServiceStatus(), patch.getServiceStatus(), auditAction, operator,
                CanteenSupport.truncate(reason, CanteenBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
