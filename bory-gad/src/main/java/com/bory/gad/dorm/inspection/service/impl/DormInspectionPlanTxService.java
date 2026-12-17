package com.bory.gad.dorm.inspection.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.service.IDormBusinessHistoryService;
import com.bory.gad.dorm.inspection.constants.DormInspectionConstants;
import com.bory.gad.dorm.inspection.domain.DormInspectionPlan;
import com.bory.gad.dorm.inspection.mapper.DormInspectionPlanMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 宿舍检查计划写事务：业务历史记入 BUSINESS_INSPECTION（businessId = planId），
 * 状态审计日志业务类型 GAD_DORM_INSPECTION_PLAN。
 */
@Service
public class DormInspectionPlanTxService {

    private static final String BIZ = DormInspectionConstants.BIZ_INSPECTION_PLAN;

    private static final String LABEL = "检查计划";

    private final DormInspectionPlanMapper planMapper;

    private final IDormBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public DormInspectionPlanTxService(DormInspectionPlanMapper planMapper,
                                       IDormBusinessHistoryService businessHistoryService,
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
    public Long create(DormInspectionPlan plan, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        plan.setId(null);
        plan.setPlanNo(numberGenerator.next(DormInspectionConstants.NUMBER_PLAN, null));
        if (plan.getStatus() == null) {
            plan.setStatus(DormInspectionConstants.PLAN_STATUS_ACTIVE);
        }
        plan.setCreatedBy(operator.getOperatorId());
        plan.setCreatedAt(now);
        plan.setUpdatedAt(now);
        try {
            planMapper.insert(plan);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("检查计划编号已存在");
        }
        businessHistoryService.record(plan.getCompanyId(), DormBaseConstants.BUSINESS_INSPECTION,
                plan.getId(), DormBaseConstants.BIZ_CHANGE_CREATE, null,
                DormInspectionSupport.planSnapshot(plan), reason, operator.getOperatorId());
        auditTrail.logStatus(plan.getCompanyId(), BIZ, plan.getId(), StatusLog.DIM_BUSINESS,
                null, plan.getStatus(), DormInspectionConstants.ACTION_CREATE, operator,
                DormInspectionSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, plan.getId(),
                plan.getCompanyId(), operator.getOperatorId());
        return plan.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(DormInspectionPlan current, DormInspectionPlan patch, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = planMapper.update(null, Wrappers.<DormInspectionPlan>lambdaUpdate()
                .set(DormInspectionPlan::getPlanName, patch.getPlanName())
                .set(DormInspectionPlan::getInspectionScope, patch.getInspectionScope())
                .set(DormInspectionPlan::getBuildingId, patch.getBuildingId())
                .set(DormInspectionPlan::getFloorId, patch.getFloorId())
                .set(DormInspectionPlan::getRoomId, patch.getRoomId())
                .set(DormInspectionPlan::getInspectionType, patch.getInspectionType())
                .set(DormInspectionPlan::getFrequencyType, patch.getFrequencyType())
                .set(DormInspectionPlan::getPlannedStartDate, patch.getPlannedStartDate())
                .set(DormInspectionPlan::getPlannedEndDate, patch.getPlannedEndDate())
                .set(DormInspectionPlan::getResponsibleEmployeeId, patch.getResponsibleEmployeeId())
                .set(DormInspectionPlan::getRemark, patch.getRemark())
                .set(DormInspectionPlan::getUpdatedAt, now)
                .eq(DormInspectionPlan::getId, current.getId())
                .eq(DormInspectionPlan::getCompanyId, current.getCompanyId())
                .eq(DormInspectionPlan::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        patch.setUpdatedAt(now);
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_INSPECTION,
                current.getId(), DormBaseConstants.BIZ_CHANGE_UPDATE,
                DormInspectionSupport.planSnapshot(current),
                DormInspectionSupport.planSnapshot(patch),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), DormInspectionConstants.ACTION_UPDATE, operator,
                DormInspectionSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(DormInspectionPlan current, DormInspectionPlan patch, String reason,
                             OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = planMapper.update(null, Wrappers.<DormInspectionPlan>lambdaUpdate()
                .set(DormInspectionPlan::getStatus, patch.getStatus())
                .set(DormInspectionPlan::getUpdatedAt, now)
                .eq(DormInspectionPlan::getId, current.getId())
                .eq(DormInspectionPlan::getCompanyId, current.getCompanyId())
                .eq(DormInspectionPlan::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        patch.setUpdatedAt(now);
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_INSPECTION,
                current.getId(), DormBaseConstants.BIZ_CHANGE_STATUS,
                DormInspectionSupport.planSnapshot(current),
                DormInspectionSupport.planSnapshot(patch),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), patch.getStatus(), DormInspectionConstants.ACTION_STATUS, operator,
                DormInspectionSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
