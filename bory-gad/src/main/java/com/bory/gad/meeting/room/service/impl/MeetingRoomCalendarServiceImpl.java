package com.bory.gad.meeting.room.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.meeting.room.constants.MeetingRoomConstants;
import com.bory.gad.meeting.room.domain.MeetingRoom;
import com.bory.gad.meeting.room.domain.MeetingRoomCalendar;
import com.bory.gad.meeting.room.dto.MeetingRoomCalendarQuery;
import com.bory.gad.meeting.room.dto.MeetingRoomCalendarUpsertRequest;
import com.bory.gad.meeting.room.mapper.MeetingRoomCalendarMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomMapper;
import com.bory.gad.meeting.room.service.IMeetingRoomCalendarService;
import com.bory.gad.meeting.room.vo.MeetingRoomCalendarVO;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 会议室特殊开放日历编排（gad_meeting_room_calendar）。
 *
 * <p>company_id 落表隔离。calendar_type 取 OPEN/CLOSED：
 * OPEN 必须成对填写开始/结束时间且 start_time &lt; end_time；CLOSED 禁止填写时间。
 * 唯一键 (room_id, calendar_date, start_time)：OPEN 通过等值判重，CLOSED 因 start_time 为 NULL 需在服务层用 IS NULL 判重。
 */
@Service
public class MeetingRoomCalendarServiceImpl implements IMeetingRoomCalendarService {

    private static final String BIZ = MeetingRoomCalendarTxService.BIZ;

    private final MeetingRoomCalendarTxService txService;

    private final MeetingRoomCalendarMapper calendarMapper;

    private final MeetingRoomMapper roomMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public MeetingRoomCalendarServiceImpl(MeetingRoomCalendarTxService txService,
                                          MeetingRoomCalendarMapper calendarMapper,
                                          MeetingRoomMapper roomMapper,
                                          IdempotencyGuard idempotencyGuard,
                                          CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.calendarMapper = calendarMapper;
        this.roomMapper = roomMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<MeetingRoomCalendarVO> page(MeetingRoomCalendarQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = MeetingRoomSupport.requireCompany(query.getCompanyId());
        String calendarType = MeetingRoomSupport.normalizeOptionalOrNull(query.getCalendarType(),
                MeetingRoomConstants.CALENDAR_TYPES, "日历类型");
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<MeetingRoomCalendar> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<MeetingRoomCalendar>lambdaQuery()
                .eq(MeetingRoomCalendar::getCompanyId, companyId)
                .eq(query.getRoomId() != null, MeetingRoomCalendar::getRoomId, query.getRoomId())
                .eq(calendarType != null, MeetingRoomCalendar::getCalendarType, calendarType)
                .ge(query.getDateFrom() != null, MeetingRoomCalendar::getCalendarDate, query.getDateFrom())
                .le(query.getDateTo() != null, MeetingRoomCalendar::getCalendarDate, query.getDateTo())
                .orderByAsc(MeetingRoomCalendar::getCalendarDate)
                .orderByAsc(MeetingRoomCalendar::getStartTime)
                .orderByAsc(MeetingRoomCalendar::getId);
        IPage<MeetingRoomCalendar> source = calendarMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<MeetingRoomCalendarVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public String create(MeetingRoomCalendarUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MeetingRoomSupport.requireCompany(request.getCompanyId());
        Long roomId = ValueFormats.requireId(request.getRoomId(), "会议室ID");
        CalendarFields fields = normalizeFields(request);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingRoomConstants.ACTION_CREATE,
                MeetingRoomSupport.str(companyId), MeetingRoomSupport.str(roomId),
                MeetingRoomSupport.date(fields.calendarDate), fields.calendarType,
                MeetingRoomSupport.time(fields.startTime), MeetingRoomSupport.time(fields.endTime), fields.reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        MeetingRoom room = requireRoom(companyId, roomId, true);
        requireUniqueSlot(roomId, fields.calendarDate, fields.startTime, null);
        MeetingRoomCalendar calendar = new MeetingRoomCalendar();
        calendar.setCompanyId(companyId);
        calendar.setRoomId(roomId);
        calendar.setCalendarDate(fields.calendarDate);
        calendar.setCalendarType(fields.calendarType);
        calendar.setStartTime(fields.startTime);
        calendar.setEndTime(fields.endTime);
        calendar.setReason(fields.reason);
        return String.valueOf(txService.create(calendar, room, operator, key, fingerprint));
    }

    @Override
    public void update(MeetingRoomCalendarUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = MeetingRoomSupport.requireCompany(request.getCompanyId());
        Long calendarId = ValueFormats.requireId(request.getId(), "特殊日历ID");
        if (request.getRoomId() != null) {
            ValueFormats.requireId(request.getRoomId(), "会议室ID");
        }
        CalendarFields fields = normalizeFields(request);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingRoomConstants.ACTION_UPDATE,
                MeetingRoomSupport.str(companyId), MeetingRoomSupport.str(calendarId),
                MeetingRoomSupport.str(request.getRoomId()), MeetingRoomSupport.date(fields.calendarDate),
                fields.calendarType, MeetingRoomSupport.time(fields.startTime),
                MeetingRoomSupport.time(fields.endTime), fields.reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingRoomCalendar current = calendarMapper.selectById(calendarId);
        if (current == null || !companyId.equals(current.getCompanyId())) {
            throw new ServiceException("会议室特殊日历不存在或无权访问");
        }
        MeetingRoom room = roomMapper.selectById(current.getRoomId());
        if (room == null || !companyId.equals(room.getCompanyId())) {
            throw new ServiceException("会议室特殊日历不存在或无权访问");
        }
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        if (request.getRoomId() != null && !request.getRoomId().equals(current.getRoomId())) {
            throw new ServiceException("特殊日历不允许跨会议室调整");
        }
        requireUniqueSlot(current.getRoomId(), fields.calendarDate, fields.startTime, calendarId);
        MeetingRoomCalendar patch = new MeetingRoomCalendar();
        patch.setCalendarDate(fields.calendarDate);
        patch.setCalendarType(fields.calendarType);
        patch.setStartTime(fields.startTime);
        patch.setEndTime(fields.endTime);
        patch.setReason(fields.reason);
        txService.update(current, patch, room, operator, key, fingerprint);
    }

    @Override
    public void delete(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = MeetingRoomSupport.requireCompany(companyId);
        Long calendarId = ValueFormats.requireId(id, "特殊日历ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, MeetingRoomConstants.ACTION_DELETE,
                MeetingRoomSupport.str(resolvedCompanyId), MeetingRoomSupport.str(calendarId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        MeetingRoomCalendar current = calendarMapper.selectById(calendarId);
        if (current == null || !resolvedCompanyId.equals(current.getCompanyId())) {
            throw new ServiceException("会议室特殊日历不存在或无权访问");
        }
        MeetingRoom room = roomMapper.selectById(current.getRoomId());
        if (room == null || !resolvedCompanyId.equals(room.getCompanyId())) {
            throw new ServiceException("会议室特殊日历不存在或无权访问");
        }
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        txService.delete(current, room, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private MeetingRoom requireRoom(Long companyId, Long roomId, boolean write) {
        Long resolvedCompanyId = MeetingRoomSupport.requireCompany(companyId);
        Long resolvedRoomId = ValueFormats.requireId(roomId, "会议室ID");
        MeetingRoom room = roomMapper.selectById(resolvedRoomId);
        if (room == null || !resolvedCompanyId.equals(room.getCompanyId())) {
            throw new ServiceException("会议室不存在或无权访问");
        }
        if (write) {
            companyScopeResolver.assertWritable(OperatorContext.current().getOperatorId(), resolvedCompanyId);
        }
        return room;
    }

    private void requireUniqueSlot(Long roomId, LocalDate calendarDate, LocalTime startTime, Long excludeId) {
        var wrapper = Wrappers.<MeetingRoomCalendar>lambdaQuery()
                .eq(MeetingRoomCalendar::getRoomId, roomId)
                .eq(MeetingRoomCalendar::getCalendarDate, calendarDate)
                .ne(excludeId != null, MeetingRoomCalendar::getId, excludeId);
        if (startTime == null) {
            wrapper.isNull(MeetingRoomCalendar::getStartTime);
        } else {
            wrapper.eq(MeetingRoomCalendar::getStartTime, startTime);
        }
        Long count = calendarMapper.selectCount(wrapper);
        if (count != null && count > 0L) {
            throw new ServiceException("会议室特殊日历在该日期与开始时间已存在记录");
        }
    }

    private static CalendarFields normalizeFields(MeetingRoomCalendarUpsertRequest request) {
        CalendarFields fields = new CalendarFields();
        if (request.getCalendarDate() == null) {
            throw new ServiceException("日历日期不能为空");
        }
        fields.calendarDate = request.getCalendarDate();
        fields.calendarType = MeetingRoomSupport.normalizeRequired(request.getCalendarType(),
                MeetingRoomConstants.CALENDAR_TYPES, "日历类型");
        LocalTime startTime = request.getStartTime();
        LocalTime endTime = request.getEndTime();
        if ((startTime == null) != (endTime == null)) {
            throw new ServiceException("特殊开放开始时间与结束时间必须成对填写");
        }
        if (MeetingRoomConstants.CALENDAR_TYPE_OPEN.equals(fields.calendarType)) {
            if (startTime == null) {
                throw new ServiceException("特殊开放类型必须填写开始时间与结束时间");
            }
            if (!startTime.isBefore(endTime)) {
                throw new ServiceException("特殊开放开始时间必须早于结束时间");
            }
        } else {
            if (startTime != null) {
                throw new ServiceException("特殊关闭类型不允许填写开始时间与结束时间");
            }
        }
        fields.startTime = startTime;
        fields.endTime = endTime;
        fields.reason = ValueFormats.trimToNull(request.getReason(), MeetingRoomConstants.CALENDAR_REASON_MAX_LEN, "原因");
        return fields;
    }

    private MeetingRoomCalendarVO toVO(MeetingRoomCalendar calendar) {
        MeetingRoomCalendarVO vo = new MeetingRoomCalendarVO();
        vo.setId(ValueFormats.id(calendar.getId()));
        vo.setCompanyId(ValueFormats.id(calendar.getCompanyId()));
        vo.setRoomId(ValueFormats.id(calendar.getRoomId()));
        vo.setCalendarDate(MeetingRoomSupport.date(calendar.getCalendarDate()));
        vo.setCalendarType(calendar.getCalendarType());
        vo.setStartTime(MeetingRoomSupport.time(calendar.getStartTime()));
        vo.setEndTime(MeetingRoomSupport.time(calendar.getEndTime()));
        vo.setReason(calendar.getReason());
        vo.setCreatedBy(ValueFormats.id(calendar.getCreatedBy()));
        vo.setCreatedAt(MeetingRoomSupport.dateTime(calendar.getCreatedAt()));
        return vo;
    }

    private static final class CalendarFields {
        private LocalDate calendarDate;
        private String calendarType;
        private LocalTime startTime;
        private LocalTime endTime;
        private String reason;
    }
}
