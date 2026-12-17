package com.bory.gad.meeting.room.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.meeting.room.constants.MeetingRoomConstants;
import com.bory.gad.meeting.room.domain.MeetingRoom;
import com.bory.gad.meeting.room.domain.MeetingRoomStatusHistory;
import com.bory.gad.meeting.room.domain.MeetingRoomVersion;
import com.bory.gad.meeting.room.mapper.MeetingRoomMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomStatusHistoryMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomVersionMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 会议室档案写事务：主档、版本快照、状态历史、状态审计与幂等键同事务；
 * CAS 失败或唯一键冲突整体回滚并释放幂等键。
 */
@Service
public class MeetingRoomTxService {

    static final String BIZ = MeetingRoomConstants.BIZ_ROOM;

    private static final String ROOM_LABEL = "会议室档案";

    private final MeetingRoomMapper roomMapper;

    private final MeetingRoomVersionMapper versionMapper;

    private final MeetingRoomStatusHistoryMapper statusHistoryMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public MeetingRoomTxService(MeetingRoomMapper roomMapper,
                                MeetingRoomVersionMapper versionMapper,
                                MeetingRoomStatusHistoryMapper statusHistoryMapper,
                                AuditTrail auditTrail,
                                IdempotencyGuard idempotencyGuard) {
        this.roomMapper = roomMapper;
        this.versionMapper = versionMapper;
        this.statusHistoryMapper = statusHistoryMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(MeetingRoom room, MeetingRoomVersion version, MeetingRoomStatusHistory initialHistory,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        room.setCreatedAt(now);
        room.setUpdatedAt(now);
        try {
            roomMapper.insert(room);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("会议室编码已存在");
        }
        insertVersion(version, room.getId(), room.getCompanyId(), operator, now);
        insertHistory(initialHistory, room.getId(), room.getCompanyId(), operator, now);
        auditTrail.logStatus(room.getCompanyId(), BIZ, room.getId(), StatusLog.DIM_BUSINESS,
                null, room.getRoomStatus(), MeetingRoomConstants.ACTION_CREATE, operator,
                MeetingRoomSupport.truncate(version.getChangeReason(),
                        MeetingRoomConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, room.getId(),
                room.getCompanyId(), operator.getOperatorId());
        return room.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(MeetingRoom current, MeetingRoom patch, MeetingRoomVersion version,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = roomMapper.update(null, Wrappers.<MeetingRoom>lambdaUpdate()
                .set(MeetingRoom::getRoomName, patch.getRoomName())
                .set(MeetingRoom::getRoomType, patch.getRoomType())
                .set(MeetingRoom::getLocationId, patch.getLocationId())
                .set(MeetingRoom::getBuildingName, patch.getBuildingName())
                .set(MeetingRoom::getFloorName, patch.getFloorName())
                .set(MeetingRoom::getRoomArea, patch.getRoomArea())
                .set(MeetingRoom::getCapacity, patch.getCapacity())
                .set(MeetingRoom::getMaxCapacity, patch.getMaxCapacity())
                .set(MeetingRoom::getLayoutType, patch.getLayoutType())
                .set(MeetingRoom::getManagerDeptId, patch.getManagerDeptId())
                .set(MeetingRoom::getManagerEmployeeId, patch.getManagerEmployeeId())
                .set(MeetingRoom::getDescription, patch.getDescription())
                .set(MeetingRoom::getVersionNo, patch.getVersionNo())
                .set(MeetingRoom::getUpdatedBy, operator.getOperatorId())
                .set(MeetingRoom::getUpdatedAt, now)
                .eq(MeetingRoom::getId, current.getId())
                .eq(MeetingRoom::getCompanyId, current.getCompanyId())
                .eq(MeetingRoom::getVersionNo, current.getVersionNo())
                .eq(MeetingRoom::getRoomStatus, current.getRoomStatus())
                .eq(MeetingRoom::getOpenStatus, current.getOpenStatus()));
        OptimisticLockUtils.checkUpdated(rows, ROOM_LABEL);
        insertVersion(version, current.getId(), current.getCompanyId(), operator, now);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getRoomStatus(), current.getRoomStatus(), MeetingRoomConstants.ACTION_UPDATE,
                operator, MeetingRoomSupport.truncate(version.getChangeReason(),
                        MeetingRoomConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(MeetingRoom current, MeetingRoom patch, MeetingRoomVersion version,
                           List<MeetingRoomStatusHistory> histories, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = roomMapper.update(null, Wrappers.<MeetingRoom>lambdaUpdate()
                .set(MeetingRoom::getRoomStatus, patch.getRoomStatus())
                .set(MeetingRoom::getOpenStatus, patch.getOpenStatus())
                .set(MeetingRoom::getVersionNo, patch.getVersionNo())
                .set(MeetingRoom::getUpdatedBy, operator.getOperatorId())
                .set(MeetingRoom::getUpdatedAt, now)
                .eq(MeetingRoom::getId, current.getId())
                .eq(MeetingRoom::getCompanyId, current.getCompanyId())
                .eq(MeetingRoom::getVersionNo, current.getVersionNo())
                .eq(MeetingRoom::getRoomStatus, current.getRoomStatus())
                .eq(MeetingRoom::getOpenStatus, current.getOpenStatus()));
        OptimisticLockUtils.checkUpdated(rows, ROOM_LABEL);
        insertVersion(version, current.getId(), current.getCompanyId(), operator, now);
        if (histories != null) {
            for (MeetingRoomStatusHistory history : histories) {
                insertHistory(history, current.getId(), current.getCompanyId(), operator, now);
            }
        }
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getRoomStatus(), patch.getRoomStatus(), MeetingRoomConstants.ACTION_STATUS,
                operator, MeetingRoomSupport.truncate(version.getChangeReason(),
                        MeetingRoomConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    private void insertVersion(MeetingRoomVersion version, Long roomId, Long companyId,
                               OperatorContext operator, LocalDateTime now) {
        version.setId(null);
        version.setCompanyId(companyId);
        version.setRoomId(roomId);
        version.setOperatorId(operator.getOperatorId());
        version.setOperatedAt(now);
        version.setCreatedAt(now);
        versionMapper.insert(version);
    }

    private void insertHistory(MeetingRoomStatusHistory history, Long roomId, Long companyId,
                               OperatorContext operator, LocalDateTime now) {
        history.setId(null);
        history.setCompanyId(companyId);
        history.setRoomId(roomId);
        history.setOperatorId(operator.getOperatorId());
        if (history.getOperatedAt() == null) {
            history.setOperatedAt(now);
        }
        history.setCreatedAt(now);
        statusHistoryMapper.insert(history);
    }
}
