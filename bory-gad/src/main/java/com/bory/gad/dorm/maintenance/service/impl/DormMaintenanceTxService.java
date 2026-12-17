package com.bory.gad.dorm.maintenance.service.impl;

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
import com.bory.gad.dorm.maintenance.constants.DormMaintenanceConstants;
import com.bory.gad.dorm.maintenance.domain.DormMaintenance;
import com.bory.gad.dorm.maintenance.mapper.DormMaintenanceMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 宿舍维修单写事务：统一落库、CAS 条件更新、业务历史（businessType=MAINTENANCE）、
 * 状态审计日志（业务类型 GAD_DORM_MAINTENANCE）与幂等记录。
 */
@Service
public class DormMaintenanceTxService {

    private static final String BIZ = DormMaintenanceConstants.BIZ_MAINTENANCE;

    private static final String LABEL = "宿舍维修单";

    private final DormMaintenanceMapper maintenanceMapper;

    private final IDormBusinessHistoryService businessHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public DormMaintenanceTxService(DormMaintenanceMapper maintenanceMapper,
                                    IDormBusinessHistoryService businessHistoryService,
                                    AuditTrail auditTrail,
                                    IdempotencyGuard idempotencyGuard,
                                    BusinessNumberGenerator numberGenerator) {
        this.maintenanceMapper = maintenanceMapper;
        this.businessHistoryService = businessHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
    }

    // ------------------------------------------------------------ 新建

    @Transactional(rollbackFor = Exception.class)
    public Long create(DormMaintenance maintenance, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        maintenance.setId(null);
        maintenance.setMaintenanceNo(numberGenerator.next(
                DormMaintenanceConstants.NUMBER_MAINTENANCE, null));
        maintenance.setStatus(DormMaintenanceConstants.STATUS_REPORTED);
        maintenance.setCreatedBy(operator.getOperatorId());
        maintenance.setCreatedAt(now);
        maintenance.setUpdatedAt(now);
        try {
            maintenanceMapper.insert(maintenance);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("维修单号已存在");
        }
        businessHistoryService.record(maintenance.getCompanyId(), DormBaseConstants.BUSINESS_MAINTENANCE,
                maintenance.getId(), DormBaseConstants.BIZ_CHANGE_CREATE, null,
                DormMaintenanceSupport.maintenanceSnapshot(maintenance), reason, operator.getOperatorId());
        auditTrail.logStatus(maintenance.getCompanyId(), BIZ, maintenance.getId(), StatusLog.DIM_BUSINESS,
                null, DormMaintenanceConstants.STATUS_REPORTED, DormMaintenanceConstants.ACTION_CREATE,
                operator, DormMaintenanceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, maintenance.getId(),
                maintenance.getCompanyId(), operator.getOperatorId());
        return maintenance.getId();
    }

    // ------------------------------------------------------------ 编辑基础信息（REPORTED/ASSIGNED/IN_PROGRESS）

    @Transactional(rollbackFor = Exception.class)
    public void update(DormMaintenance current, DormMaintenance patch, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = maintenanceMapper.update(null, Wrappers.<DormMaintenance>lambdaUpdate()
                .set(DormMaintenance::getBuildingId, patch.getBuildingId())
                .set(DormMaintenance::getRoomId, patch.getRoomId())
                .set(DormMaintenance::getFacilityId, patch.getFacilityId())
                .set(DormMaintenance::getApplicantEmployeeId, patch.getApplicantEmployeeId())
                .set(DormMaintenance::getApplicantName, patch.getApplicantName())
                .set(DormMaintenance::getMaintenanceType, patch.getMaintenanceType())
                .set(DormMaintenance::getPriority, patch.getPriority())
                .set(DormMaintenance::getProblemDescription, patch.getProblemDescription())
                .set(DormMaintenance::getReportedAt, patch.getReportedAt())
                .set(DormMaintenance::getPlannedStartAt, patch.getPlannedStartAt())
                .set(DormMaintenance::getEstimatedCost, patch.getEstimatedCost())
                .set(DormMaintenance::getActualCost, patch.getActualCost())
                .set(DormMaintenance::getCurrencyCode, patch.getCurrencyCode())
                .set(DormMaintenance::getUpdatedAt, now)
                .eq(DormMaintenance::getId, current.getId())
                .eq(DormMaintenance::getCompanyId, current.getCompanyId())
                .eq(DormMaintenance::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        patch.setUpdatedAt(now);
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_MAINTENANCE,
                current.getId(), DormBaseConstants.BIZ_CHANGE_UPDATE,
                DormMaintenanceSupport.maintenanceSnapshot(current),
                DormMaintenanceSupport.maintenanceSnapshot(patch),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), DormMaintenanceConstants.ACTION_UPDATE, operator,
                DormMaintenanceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 指派（REPORTED→ASSIGNED / ASSIGNED 重新指派）

    @Transactional(rollbackFor = Exception.class)
    public void assign(DormMaintenance current, DormMaintenance patch, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = maintenanceMapper.update(null, Wrappers.<DormMaintenance>lambdaUpdate()
                .set(DormMaintenance::getStatus, DormMaintenanceConstants.STATUS_ASSIGNED)
                .set(DormMaintenance::getAssignedTo, patch.getAssignedTo())
                .set(DormMaintenance::getServiceProviderId, patch.getServiceProviderId())
                .set(DormMaintenance::getUpdatedAt, now)
                .eq(DormMaintenance::getId, current.getId())
                .eq(DormMaintenance::getCompanyId, current.getCompanyId())
                .eq(DormMaintenance::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        patch.setStatus(DormMaintenanceConstants.STATUS_ASSIGNED);
        patch.setUpdatedAt(now);
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_MAINTENANCE,
                current.getId(), DormBaseConstants.BIZ_CHANGE_STATUS,
                DormMaintenanceSupport.maintenanceSnapshot(current),
                DormMaintenanceSupport.maintenanceSnapshot(patch),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), DormMaintenanceConstants.STATUS_ASSIGNED,
                DormMaintenanceConstants.ACTION_ASSIGN, operator,
                DormMaintenanceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 开始维修（ASSIGNED→IN_PROGRESS）

    @Transactional(rollbackFor = Exception.class)
    public void start(DormMaintenance current, DormMaintenance patch, String reason, OperatorContext operator,
                      String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = maintenanceMapper.update(null, Wrappers.<DormMaintenance>lambdaUpdate()
                .set(DormMaintenance::getStatus, DormMaintenanceConstants.STATUS_IN_PROGRESS)
                .set(DormMaintenance::getActualStartAt, patch.getActualStartAt())
                .set(DormMaintenance::getUpdatedAt, now)
                .eq(DormMaintenance::getId, current.getId())
                .eq(DormMaintenance::getCompanyId, current.getCompanyId())
                .eq(DormMaintenance::getStatus, DormMaintenanceConstants.STATUS_ASSIGNED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        patch.setStatus(DormMaintenanceConstants.STATUS_IN_PROGRESS);
        patch.setUpdatedAt(now);
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_MAINTENANCE,
                current.getId(), DormBaseConstants.BIZ_CHANGE_STATUS,
                DormMaintenanceSupport.maintenanceSnapshot(current),
                DormMaintenanceSupport.maintenanceSnapshot(patch),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), DormMaintenanceConstants.STATUS_IN_PROGRESS,
                DormMaintenanceConstants.ACTION_START, operator,
                DormMaintenanceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 完成维修（IN_PROGRESS→COMPLETED）

    @Transactional(rollbackFor = Exception.class)
    public void complete(DormMaintenance current, DormMaintenance patch, String reason, OperatorContext operator,
                         String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = maintenanceMapper.update(null, Wrappers.<DormMaintenance>lambdaUpdate()
                .set(DormMaintenance::getStatus, DormMaintenanceConstants.STATUS_COMPLETED)
                .set(DormMaintenance::getMaintenanceResult, patch.getMaintenanceResult())
                .set(DormMaintenance::getActualCost, patch.getActualCost())
                .set(DormMaintenance::getCurrencyCode, patch.getCurrencyCode())
                .set(DormMaintenance::getCompletedAt, patch.getCompletedAt())
                .set(DormMaintenance::getUpdatedAt, now)
                .eq(DormMaintenance::getId, current.getId())
                .eq(DormMaintenance::getCompanyId, current.getCompanyId())
                .eq(DormMaintenance::getStatus, DormMaintenanceConstants.STATUS_IN_PROGRESS));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        patch.setStatus(DormMaintenanceConstants.STATUS_COMPLETED);
        patch.setUpdatedAt(now);
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_MAINTENANCE,
                current.getId(), DormBaseConstants.BIZ_CHANGE_COMPLETE,
                DormMaintenanceSupport.maintenanceSnapshot(current),
                DormMaintenanceSupport.maintenanceSnapshot(patch),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), DormMaintenanceConstants.STATUS_COMPLETED,
                DormMaintenanceConstants.ACTION_COMPLETE, operator,
                DormMaintenanceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 验收（COMPLETED→VERIFIED / IN_PROGRESS 返工）

    @Transactional(rollbackFor = Exception.class)
    public void verify(DormMaintenance current, DormMaintenance patch, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = maintenanceMapper.update(null, Wrappers.<DormMaintenance>lambdaUpdate()
                .set(DormMaintenance::getStatus, patch.getStatus())
                .set(DormMaintenance::getVerificationResult, patch.getVerificationResult())
                .set(DormMaintenance::getVerifiedBy, patch.getVerifiedBy())
                .set(DormMaintenance::getVerifiedAt, patch.getVerifiedAt())
                .set(DormMaintenance::getUpdatedAt, now)
                .eq(DormMaintenance::getId, current.getId())
                .eq(DormMaintenance::getCompanyId, current.getCompanyId())
                .eq(DormMaintenance::getStatus, DormMaintenanceConstants.STATUS_COMPLETED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        patch.setUpdatedAt(now);
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_MAINTENANCE,
                current.getId(), DormBaseConstants.BIZ_CHANGE_CONFIRM,
                DormMaintenanceSupport.maintenanceSnapshot(current),
                DormMaintenanceSupport.maintenanceSnapshot(patch),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), patch.getStatus(), DormMaintenanceConstants.ACTION_VERIFY, operator,
                DormMaintenanceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 取消

    @Transactional(rollbackFor = Exception.class)
    public void cancel(DormMaintenance current, DormMaintenance patch, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = maintenanceMapper.update(null, Wrappers.<DormMaintenance>lambdaUpdate()
                .set(DormMaintenance::getStatus, DormMaintenanceConstants.STATUS_CANCELLED)
                .set(DormMaintenance::getUpdatedAt, now)
                .eq(DormMaintenance::getId, current.getId())
                .eq(DormMaintenance::getCompanyId, current.getCompanyId())
                .eq(DormMaintenance::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        patch.setStatus(DormMaintenanceConstants.STATUS_CANCELLED);
        patch.setUpdatedAt(now);
        businessHistoryService.record(current.getCompanyId(), DormBaseConstants.BUSINESS_MAINTENANCE,
                current.getId(), DormBaseConstants.BIZ_CHANGE_CANCEL,
                DormMaintenanceSupport.maintenanceSnapshot(current),
                DormMaintenanceSupport.maintenanceSnapshot(patch),
                reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), DormMaintenanceConstants.STATUS_CANCELLED,
                DormMaintenanceConstants.ACTION_CANCEL, operator,
                DormMaintenanceSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
