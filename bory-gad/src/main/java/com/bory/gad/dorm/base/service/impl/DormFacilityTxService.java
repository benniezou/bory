package com.bory.gad.dorm.base.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.domain.DormFacility;
import com.bory.gad.dorm.base.mapper.DormFacilityMapper;
import com.bory.gad.dorm.base.service.IDormMasterHistoryService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 宿舍设施档案写事务：主档、状态审计、档案变更历史与幂等键同事务。 */
@Service
public class DormFacilityTxService {

    private static final String BIZ = DormBaseConstants.BIZ_FACILITY;

    private static final String LABEL = "宿舍设施档案";

    private final DormFacilityMapper facilityMapper;

    private final IDormMasterHistoryService masterHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public DormFacilityTxService(DormFacilityMapper facilityMapper,
                                 IDormMasterHistoryService masterHistoryService,
                                 AuditTrail auditTrail,
                                 IdempotencyGuard idempotencyGuard) {
        this.facilityMapper = facilityMapper;
        this.masterHistoryService = masterHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(DormFacility facility, String afterJson, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        facility.setCreatedAt(now);
        facility.setUpdatedAt(now);
        try {
            facilityMapper.insert(facility);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("设施编码已存在");
        }
        masterHistoryService.record(facility.getCompanyId(), DormBaseConstants.OBJECT_FACILITY,
                facility.getId(), DormBaseConstants.CHANGE_CREATE, null, afterJson, reason,
                operator.getOperatorId());
        auditTrail.logStatus(facility.getCompanyId(), BIZ, facility.getId(), StatusLog.DIM_BUSINESS,
                null, facility.getFacilityStatus(), DormBaseConstants.ACTION_CREATE, operator,
                DormSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, facility.getId(),
                facility.getCompanyId(), operator.getOperatorId());
        return facility.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(DormFacility current, DormFacility patch, String beforeJson, String afterJson,
                       String reason, OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows;
        try {
            rows = facilityMapper.update(null, Wrappers.<DormFacility>lambdaUpdate()
                    .set(DormFacility::getFacilityCode, patch.getFacilityCode())
                    .set(DormFacility::getFacilityName, patch.getFacilityName())
                    .set(DormFacility::getFacilityType, patch.getFacilityType())
                    .set(DormFacility::getBuildingId, patch.getBuildingId())
                    .set(DormFacility::getRoomId, patch.getRoomId())
                    .set(DormFacility::getLocationId, patch.getLocationId())
                    .set(DormFacility::getResourceId, patch.getResourceId())
                    .set(DormFacility::getAssetId, patch.getAssetId())
                    .set(DormFacility::getQuantity, patch.getQuantity())
                    .set(DormFacility::getPurchaseDate, patch.getPurchaseDate())
                    .set(DormFacility::getWarrantyExpiry, patch.getWarrantyExpiry())
                    .set(DormFacility::getRemark, patch.getRemark())
                    .set(DormFacility::getUpdatedAt, LocalDateTime.now())
                    .eq(DormFacility::getId, current.getId())
                    .eq(DormFacility::getCompanyId, current.getCompanyId())
                    .eq(DormFacility::getFacilityStatus, current.getFacilityStatus()));
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("设施编码已存在");
        }
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        masterHistoryService.record(current.getCompanyId(), DormBaseConstants.OBJECT_FACILITY,
                current.getId(), DormBaseConstants.CHANGE_UPDATE, beforeJson, afterJson, reason,
                operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getFacilityStatus(), current.getFacilityStatus(), DormBaseConstants.ACTION_UPDATE,
                operator, DormSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(DormFacility current, String targetStatus, String beforeJson, String afterJson,
                           String reason, OperatorContext operator, String idempotencyKey,
                           String fingerprint) {
        int rows = facilityMapper.update(null, Wrappers.<DormFacility>lambdaUpdate()
                .set(DormFacility::getFacilityStatus, targetStatus)
                .set(DormFacility::getUpdatedAt, LocalDateTime.now())
                .eq(DormFacility::getId, current.getId())
                .eq(DormFacility::getCompanyId, current.getCompanyId())
                .eq(DormFacility::getFacilityStatus, current.getFacilityStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        masterHistoryService.record(current.getCompanyId(), DormBaseConstants.OBJECT_FACILITY,
                current.getId(), DormBaseConstants.CHANGE_STATUS, beforeJson, afterJson, reason,
                operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getFacilityStatus(), targetStatus, DormBaseConstants.ACTION_STATUS, operator,
                DormSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
