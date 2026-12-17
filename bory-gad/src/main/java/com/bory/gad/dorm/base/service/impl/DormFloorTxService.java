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
import com.bory.gad.dorm.base.domain.DormFloor;
import com.bory.gad.dorm.base.mapper.DormFloorMapper;
import com.bory.gad.dorm.base.service.IDormMasterHistoryService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 宿舍楼层档案写事务：楼层表无 company_id，审计/历史/幂等公司取自所属楼栋；CAS 以 id+buildingId+status 拦截并发。 */
@Service
public class DormFloorTxService {

    private static final String BIZ = DormBaseConstants.BIZ_FLOOR;

    private static final String LABEL = "宿舍楼层档案";

    private final DormFloorMapper floorMapper;

    private final IDormMasterHistoryService masterHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public DormFloorTxService(DormFloorMapper floorMapper,
                              IDormMasterHistoryService masterHistoryService,
                              AuditTrail auditTrail,
                              IdempotencyGuard idempotencyGuard) {
        this.floorMapper = floorMapper;
        this.masterHistoryService = masterHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(DormBuilding building, DormFloor floor, String afterJson, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        floor.setCreatedAt(now);
        floor.setUpdatedAt(now);
        try {
            floorMapper.insert(floor);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("楼层编码或序号已存在");
        }
        Long companyId = building.getCompanyId();
        masterHistoryService.record(companyId, DormBaseConstants.OBJECT_FLOOR, floor.getId(),
                DormBaseConstants.CHANGE_CREATE, null, afterJson, reason, operator.getOperatorId());
        auditTrail.logStatus(companyId, BIZ, floor.getId(), StatusLog.DIM_BUSINESS,
                null, floor.getStatus(), DormBaseConstants.ACTION_CREATE, operator,
                DormSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, floor.getId(), companyId,
                operator.getOperatorId());
        return floor.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(DormBuilding building, DormFloor current, DormFloor patch, String beforeJson,
                       String afterJson, String reason, OperatorContext operator, String idempotencyKey,
                       String fingerprint) {
        int rows;
        try {
            rows = floorMapper.update(null, Wrappers.<DormFloor>lambdaUpdate()
                    .set(DormFloor::getFloorCode, patch.getFloorCode())
                    .set(DormFloor::getFloorName, patch.getFloorName())
                    .set(DormFloor::getFloorNumber, patch.getFloorNumber())
                    .set(DormFloor::getRoomCount, patch.getRoomCount())
                    .set(DormFloor::getRemark, patch.getRemark())
                    .set(DormFloor::getUpdatedAt, LocalDateTime.now())
                    .eq(DormFloor::getId, current.getId())
                    .eq(DormFloor::getBuildingId, current.getBuildingId())
                    .eq(DormFloor::getStatus, current.getStatus()));
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("楼层编码或序号已存在");
        }
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        Long companyId = building.getCompanyId();
        masterHistoryService.record(companyId, DormBaseConstants.OBJECT_FLOOR, current.getId(),
                DormBaseConstants.CHANGE_UPDATE, beforeJson, afterJson, reason, operator.getOperatorId());
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), DormBaseConstants.ACTION_UPDATE, operator,
                DormSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(DormBuilding building, DormFloor current, String targetStatus, String beforeJson,
                           String afterJson, String reason, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        int rows = floorMapper.update(null, Wrappers.<DormFloor>lambdaUpdate()
                .set(DormFloor::getStatus, targetStatus)
                .set(DormFloor::getUpdatedAt, LocalDateTime.now())
                .eq(DormFloor::getId, current.getId())
                .eq(DormFloor::getBuildingId, current.getBuildingId())
                .eq(DormFloor::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        Long companyId = building.getCompanyId();
        masterHistoryService.record(companyId, DormBaseConstants.OBJECT_FLOOR, current.getId(),
                DormBaseConstants.CHANGE_STATUS, beforeJson, afterJson, reason, operator.getOperatorId());
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), targetStatus, DormBaseConstants.ACTION_STATUS, operator,
                DormSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }
}
