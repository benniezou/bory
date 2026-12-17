package com.bory.gad.meeting.room.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.meeting.room.constants.MeetingRoomConstants;
import com.bory.gad.meeting.room.domain.MeetingRoom;
import com.bory.gad.meeting.room.domain.MeetingRoomOpening;
import com.bory.gad.meeting.room.mapper.MeetingRoomOpeningMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 会议室开放时段写事务：时段主档、状态审计与幂等键同事务。 */
@Service
public class MeetingRoomOpeningTxService {

    static final String BIZ = MeetingRoomConstants.BIZ_OPENING;

    private static final String OPENING_LABEL = "会议室开放时段";

    private final MeetingRoomOpeningMapper openingMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public MeetingRoomOpeningTxService(MeetingRoomOpeningMapper openingMapper,
                                       AuditTrail auditTrail,
                                       IdempotencyGuard idempotencyGuard) {
        this.openingMapper = openingMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(MeetingRoomOpening opening, MeetingRoom room, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        opening.setCreatedAt(now);
        openingMapper.insert(opening);
        auditTrail.logStatus(room.getCompanyId(), BIZ, opening.getId(), StatusLog.DIM_BUSINESS,
                null, MeetingRoomConstants.STATUS_ACTIVE, MeetingRoomConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, opening.getId(),
                room.getCompanyId(), operator.getOperatorId());
        return opening.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(MeetingRoomOpening current, MeetingRoomOpening patch, MeetingRoom room,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = openingMapper.update(null, Wrappers.<MeetingRoomOpening>lambdaUpdate()
                .set(MeetingRoomOpening::getWeekday, patch.getWeekday())
                .set(MeetingRoomOpening::getStartTime, patch.getStartTime())
                .set(MeetingRoomOpening::getEndTime, patch.getEndTime())
                .set(MeetingRoomOpening::getEffectiveFrom, patch.getEffectiveFrom())
                .set(MeetingRoomOpening::getEffectiveTo, patch.getEffectiveTo())
                .set(MeetingRoomOpening::getIsOpen, patch.getIsOpen())
                .set(MeetingRoomOpening::getRemark, patch.getRemark())
                .eq(MeetingRoomOpening::getId, current.getId())
                .eq(MeetingRoomOpening::getRoomId, current.getRoomId())
                .eq(MeetingRoomOpening::getWeekday, current.getWeekday())
                .eq(MeetingRoomOpening::getStartTime, current.getStartTime()));
        OptimisticLockUtils.checkUpdated(rows, OPENING_LABEL);
        auditTrail.logStatus(room.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                MeetingRoomConstants.STATUS_ACTIVE, MeetingRoomConstants.STATUS_ACTIVE,
                MeetingRoomConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                room.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(MeetingRoomOpening current, MeetingRoom room, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = openingMapper.delete(Wrappers.<MeetingRoomOpening>lambdaQuery()
                .eq(MeetingRoomOpening::getId, current.getId())
                .eq(MeetingRoomOpening::getRoomId, current.getRoomId()));
        OptimisticLockUtils.checkUpdated(rows, OPENING_LABEL);
        auditTrail.logStatus(room.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                MeetingRoomConstants.STATUS_ACTIVE, "DELETED", MeetingRoomConstants.ACTION_DELETE,
                operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                room.getCompanyId(), operator.getOperatorId());
    }
}
