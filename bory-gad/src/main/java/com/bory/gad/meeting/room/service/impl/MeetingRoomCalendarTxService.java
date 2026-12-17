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
import com.bory.gad.meeting.room.domain.MeetingRoomCalendar;
import com.bory.gad.meeting.room.mapper.MeetingRoomCalendarMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 会议室特殊开放日历写事务：日历主档、状态审计与幂等键同事务。 */
@Service
public class MeetingRoomCalendarTxService {

    static final String BIZ = MeetingRoomConstants.BIZ_CALENDAR;

    private static final String CALENDAR_LABEL = "会议室特殊日历";

    private final MeetingRoomCalendarMapper calendarMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public MeetingRoomCalendarTxService(MeetingRoomCalendarMapper calendarMapper,
                                        AuditTrail auditTrail,
                                        IdempotencyGuard idempotencyGuard) {
        this.calendarMapper = calendarMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(MeetingRoomCalendar calendar, MeetingRoom room, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        calendar.setCreatedAt(now);
        calendar.setCreatedBy(operator.getOperatorId());
        try {
            calendarMapper.insert(calendar);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("会议室特殊日历在该日期与开始时间已存在记录");
        }
        auditTrail.logStatus(calendar.getCompanyId(), BIZ, calendar.getId(), StatusLog.DIM_BUSINESS,
                null, MeetingRoomConstants.STATUS_ACTIVE, MeetingRoomConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, calendar.getId(),
                calendar.getCompanyId(), operator.getOperatorId());
        return calendar.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(MeetingRoomCalendar current, MeetingRoomCalendar patch, MeetingRoom room,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        int rows = calendarMapper.update(null, Wrappers.<MeetingRoomCalendar>lambdaUpdate()
                .set(MeetingRoomCalendar::getCalendarDate, patch.getCalendarDate())
                .set(MeetingRoomCalendar::getCalendarType, patch.getCalendarType())
                .set(MeetingRoomCalendar::getStartTime, patch.getStartTime())
                .set(MeetingRoomCalendar::getEndTime, patch.getEndTime())
                .set(MeetingRoomCalendar::getReason, patch.getReason())
                .eq(MeetingRoomCalendar::getId, current.getId())
                .eq(MeetingRoomCalendar::getCompanyId, current.getCompanyId())
                .eq(MeetingRoomCalendar::getCalendarDate, current.getCalendarDate())
                .eq(MeetingRoomCalendar::getCalendarType, current.getCalendarType())
                .eq(current.getStartTime() != null, MeetingRoomCalendar::getStartTime, current.getStartTime())
                .isNull(current.getStartTime() == null, MeetingRoomCalendar::getStartTime));
        OptimisticLockUtils.checkUpdated(rows, CALENDAR_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                MeetingRoomConstants.STATUS_ACTIVE, MeetingRoomConstants.STATUS_ACTIVE,
                MeetingRoomConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(MeetingRoomCalendar current, MeetingRoom room, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = calendarMapper.delete(Wrappers.<MeetingRoomCalendar>lambdaQuery()
                .eq(MeetingRoomCalendar::getId, current.getId())
                .eq(MeetingRoomCalendar::getCompanyId, current.getCompanyId()));
        OptimisticLockUtils.checkUpdated(rows, CALENDAR_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                MeetingRoomConstants.STATUS_ACTIVE, "DELETED", MeetingRoomConstants.ACTION_DELETE,
                operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
