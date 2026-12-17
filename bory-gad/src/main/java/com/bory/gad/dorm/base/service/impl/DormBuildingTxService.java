package com.bory.gad.dorm.base.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.domain.DormBuilding;
import com.bory.gad.dorm.base.mapper.DormBuildingMapper;
import com.bory.gad.dorm.base.service.IDormMasterHistoryService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 宿舍楼栋档案写事务：主档、状态审计、档案变更历史与幂等键同事务。 */
@Service
public class DormBuildingTxService {

    private static final String BIZ = DormBaseConstants.BIZ_BUILDING;

    private static final String LABEL = "宿舍楼栋档案";

    private final DormBuildingMapper buildingMapper;

    private final IDormMasterHistoryService masterHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public DormBuildingTxService(DormBuildingMapper buildingMapper,
                                 IDormMasterHistoryService masterHistoryService,
                                 AuditTrail auditTrail,
                                 IdempotencyGuard idempotencyGuard) {
        this.buildingMapper = buildingMapper;
        this.masterHistoryService = masterHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(DormBuilding building, String afterJson, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        building.setCreatedAt(now);
        building.setUpdatedAt(now);
        try {
            buildingMapper.insert(building);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("楼栋编码已存在");
        }
        masterHistoryService.record(building.getCompanyId(), DormBaseConstants.OBJECT_BUILDING,
                building.getId(), DormBaseConstants.CHANGE_CREATE, null, afterJson, reason,
                operator.getOperatorId());
        auditTrail.logStatus(building.getCompanyId(), BIZ, building.getId(), StatusLog.DIM_BUSINESS,
                null, building.getStatus(), DormBaseConstants.ACTION_CREATE, operator,
                DormSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, building.getId(),
                building.getCompanyId(), operator.getOperatorId());
        return building.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(DormBuilding current, DormBuilding patch, String beforeJson, String afterJson,
                       String reason, OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = buildingMapper.update(null, Wrappers.<DormBuilding>lambdaUpdate()
                .set(DormBuilding::getBuildingName, patch.getBuildingName())
                .set(DormBuilding::getBuildingType, patch.getBuildingType())
                .set(DormBuilding::getLocationId, patch.getLocationId())
                .set(DormBuilding::getAddressSnapshot, patch.getAddressSnapshot())
                .set(DormBuilding::getFloorCount, patch.getFloorCount())
                .set(DormBuilding::getRoomCount, patch.getRoomCount())
                .set(DormBuilding::getBedCount, patch.getBedCount())
                .set(DormBuilding::getManagerEmployeeId, patch.getManagerEmployeeId())
                .set(DormBuilding::getContactMobile, patch.getContactMobile())
                .set(DormBuilding::getOpeningDate, patch.getOpeningDate())
                .set(DormBuilding::getClosingDate, patch.getClosingDate())
                .set(DormBuilding::getRemark, patch.getRemark())
                .set(DormBuilding::getUpdatedAt, LocalDateTime.now())
                .eq(DormBuilding::getId, current.getId())
                .eq(DormBuilding::getCompanyId, current.getCompanyId())
                .eq(DormBuilding::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        masterHistoryService.record(current.getCompanyId(), DormBaseConstants.OBJECT_BUILDING,
                current.getId(), DormBaseConstants.CHANGE_UPDATE, beforeJson, afterJson, reason,
                operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), DormBaseConstants.ACTION_UPDATE, operator,
                DormSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(DormBuilding current, String targetStatus, String beforeJson, String afterJson,
                           String reason, OperatorContext operator, String idempotencyKey,
                           String fingerprint) {
        int rows = buildingMapper.update(null, Wrappers.<DormBuilding>lambdaUpdate()
                .set(DormBuilding::getStatus, targetStatus)
                .set(DormBuilding::getUpdatedAt, LocalDateTime.now())
                .eq(DormBuilding::getId, current.getId())
                .eq(DormBuilding::getCompanyId, current.getCompanyId())
                .eq(DormBuilding::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        masterHistoryService.record(current.getCompanyId(), DormBaseConstants.OBJECT_BUILDING,
                current.getId(), DormBaseConstants.CHANGE_STATUS, beforeJson, afterJson, reason,
                operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), targetStatus, DormBaseConstants.ACTION_STATUS, operator,
                DormSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
