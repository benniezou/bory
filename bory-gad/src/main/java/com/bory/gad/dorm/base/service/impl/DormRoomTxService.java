package com.bory.gad.dorm.base.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.domain.DormRoom;
import com.bory.gad.dorm.base.mapper.DormRoomMapper;
import com.bory.gad.dorm.base.service.IDormMasterHistoryService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 宿舍房间档案写事务：主档、状态审计、档案变更历史与幂等键同事务；
 * CAS 条件同时校验 status 与 current_occupancy，拦截并发入住导致的容量/状态覆盖。
 */
@Service
public class DormRoomTxService {

    private static final String BIZ = DormBaseConstants.BIZ_ROOM;

    private static final String LABEL = "宿舍房间档案";

    private final DormRoomMapper roomMapper;

    private final IDormMasterHistoryService masterHistoryService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public DormRoomTxService(DormRoomMapper roomMapper,
                             IDormMasterHistoryService masterHistoryService,
                             AuditTrail auditTrail,
                             IdempotencyGuard idempotencyGuard) {
        this.roomMapper = roomMapper;
        this.masterHistoryService = masterHistoryService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(DormRoom room, String afterJson, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        room.setCreatedAt(now);
        room.setUpdatedAt(now);
        try {
            roomMapper.insert(room);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("房间编码已存在");
        }
        masterHistoryService.record(room.getCompanyId(), DormBaseConstants.OBJECT_ROOM, room.getId(),
                DormBaseConstants.CHANGE_CREATE, null, afterJson, reason, operator.getOperatorId());
        auditTrail.logStatus(room.getCompanyId(), BIZ, room.getId(), StatusLog.DIM_BUSINESS,
                null, room.getStatus(), DormBaseConstants.ACTION_CREATE, operator,
                DormSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, room.getId(),
                room.getCompanyId(), operator.getOperatorId());
        return room.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(DormRoom current, DormRoom patch, String beforeJson, String afterJson,
                       String reason, OperatorContext operator, String idempotencyKey, String fingerprint) {
        int occupancy = current.getCurrentOccupancy() == null ? 0 : current.getCurrentOccupancy();
        int rows;
        try {
            rows = roomMapper.update(null, Wrappers.<DormRoom>lambdaUpdate()
                    .set(DormRoom::getFloorId, patch.getFloorId())
                    .set(DormRoom::getRoomCode, patch.getRoomCode())
                    .set(DormRoom::getRoomName, patch.getRoomName())
                    .set(DormRoom::getRoomTypeId, patch.getRoomTypeId())
                    .set(DormRoom::getLocationId, patch.getLocationId())
                    .set(DormRoom::getGenderPolicy, patch.getGenderPolicy())
                    .set(DormRoom::getCapacity, patch.getCapacity())
                    .set(DormRoom::getRoomArea, patch.getRoomArea())
                    .set(DormRoom::getMonthlyRent, patch.getMonthlyRent())
                    .set(DormRoom::getMonthlyServiceFee, patch.getMonthlyServiceFee())
                    .set(DormRoom::getFacilities, patch.getFacilities())
                    .set(DormRoom::getManagerEmployeeId, patch.getManagerEmployeeId())
                    .set(DormRoom::getRemark, patch.getRemark())
                    .set(DormRoom::getUpdatedAt, LocalDateTime.now())
                    .eq(DormRoom::getId, current.getId())
                    .eq(DormRoom::getCompanyId, current.getCompanyId())
                    .eq(DormRoom::getStatus, current.getStatus())
                    .eq(DormRoom::getCurrentOccupancy, occupancy)
                    .eq(current.getCapacity() != null, DormRoom::getCapacity, current.getCapacity()));
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("房间编码已存在");
        }
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        masterHistoryService.record(current.getCompanyId(), DormBaseConstants.OBJECT_ROOM, current.getId(),
                DormBaseConstants.CHANGE_UPDATE, beforeJson, afterJson, reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), DormBaseConstants.ACTION_UPDATE, operator,
                DormSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(DormRoom current, String targetStatus, String beforeJson, String afterJson,
                           String reason, OperatorContext operator, String idempotencyKey,
                           String fingerprint) {
        int occupancy = current.getCurrentOccupancy() == null ? 0 : current.getCurrentOccupancy();
        int rows = roomMapper.update(null, Wrappers.<DormRoom>lambdaUpdate()
                .set(DormRoom::getStatus, targetStatus)
                .set(DormRoom::getUpdatedAt, LocalDateTime.now())
                .eq(DormRoom::getId, current.getId())
                .eq(DormRoom::getCompanyId, current.getCompanyId())
                .eq(DormRoom::getStatus, current.getStatus())
                .eq(DormRoom::getCurrentOccupancy, occupancy));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        masterHistoryService.record(current.getCompanyId(), DormBaseConstants.OBJECT_ROOM, current.getId(),
                DormBaseConstants.CHANGE_STATUS, beforeJson, afterJson, reason, operator.getOperatorId());
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), targetStatus, DormBaseConstants.ACTION_STATUS, operator,
                DormSupport.truncate(reason, DormBaseConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
