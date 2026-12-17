package com.bory.gad.meeting.room;

import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.room.constants.MeetingRoomConstants;
import com.bory.gad.meeting.room.domain.MeetingRoom;
import com.bory.gad.meeting.room.domain.MeetingRoomCalendar;
import com.bory.gad.meeting.room.dto.MeetingRoomCalendarQuery;
import com.bory.gad.meeting.room.dto.MeetingRoomCalendarUpsertRequest;
import com.bory.gad.meeting.room.mapper.MeetingRoomCalendarMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomMapper;
import com.bory.gad.meeting.room.service.impl.MeetingRoomCalendarServiceImpl;
import com.bory.gad.meeting.room.service.impl.MeetingRoomCalendarTxService;
import com.bory.gad.meeting.room.vo.MeetingRoomCalendarVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 会议室特殊开放日历编排守卫：calendar_type 枚举、OPEN 成对时间且 start &lt; end、
 * CLOSED 禁止时间、唯一键 (room_id, calendar_date, start_time) 判重（含 CLOSED 空值 isNull 判重）、
 * 更新排除自身、跨会议室调整拦截、公司隔离、删除与幂等重放。
 */
class MeetingRoomCalendarGuardTest extends MeetingRoomGuardTestBase {

    private MeetingRoomCalendarTxService txService;

    private MeetingRoomCalendarMapper calendarMapper;

    private MeetingRoomMapper roomMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private MeetingRoomCalendarServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(MeetingRoomCalendarTxService.class);
        calendarMapper = mock(MeetingRoomCalendarMapper.class);
        roomMapper = mock(MeetingRoomMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new MeetingRoomCalendarServiceImpl(txService, calendarMapper, roomMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    // ------------------------------------------------------------ 辅助

    private MeetingRoom room(long id, long companyId) {
        MeetingRoom room = new MeetingRoom();
        room.setId(id);
        room.setCompanyId(companyId);
        room.setRoomCode("GAD-MR-000001");
        room.setRoomName("一号会议室");
        room.setRoomStatus(MeetingRoomConstants.ROOM_STATUS_AVAILABLE);
        room.setOpenStatus(MeetingRoomConstants.OPEN_STATUS_OPEN);
        return room;
    }

    private MeetingRoomCalendar calendar(long id, long companyId, long roomId, LocalDate date, String type,
                                          LocalTime start, LocalTime end, String reason) {
        MeetingRoomCalendar calendar = new MeetingRoomCalendar();
        calendar.setId(id);
        calendar.setCompanyId(companyId);
        calendar.setRoomId(roomId);
        calendar.setCalendarDate(date);
        calendar.setCalendarType(type);
        calendar.setStartTime(start);
        calendar.setEndTime(end);
        calendar.setReason(reason);
        calendar.setCreatedBy(2L);
        calendar.setCreatedAt(LocalDateTime.of(2026, 1, 2, 3, 4, 5));
        return calendar;
    }

    private MeetingRoomCalendarUpsertRequest openRequest(long companyId, long roomId) {
        MeetingRoomCalendarUpsertRequest request = new MeetingRoomCalendarUpsertRequest();
        request.setCompanyId(companyId);
        request.setRoomId(roomId);
        request.setCalendarDate(LocalDate.of(2026, 5, 1));
        request.setCalendarType("open");
        request.setStartTime(LocalTime.of(9, 0));
        request.setEndTime(LocalTime.of(12, 0));
        request.setReason(" 节假日开放 ");
        return request;
    }

    private MeetingRoomCalendarUpsertRequest closedRequest(long companyId, long roomId) {
        MeetingRoomCalendarUpsertRequest request = new MeetingRoomCalendarUpsertRequest();
        request.setCompanyId(companyId);
        request.setRoomId(roomId);
        request.setCalendarDate(LocalDate.of(2026, 10, 1));
        request.setCalendarType("closed");
        request.setReason("年会闭馆");
        return request;
    }

    // ------------------------------------------------------------ 新建

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void create_openCalendar_delegatesAndChecksUniqueSlotWithTime() {
        MeetingRoom room = room(10L, 1L);
        when(roomMapper.selectById(10L)).thenReturn(room);
        when(calendarMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(any(MeetingRoomCalendar.class), eq(room), eq(operator), eq("k"), anyString()))
                .thenReturn(700L);

        String result = service.create(openRequest(1L, 10L), "k");

        assertEquals("700", result);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<Wrapper<MeetingRoomCalendar>> wrapperCaptor = ArgumentCaptor.forClass(Wrapper.class);
        verify(calendarMapper).selectCount(wrapperCaptor.capture());
        AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) wrapperCaptor.getValue();
        wrapper.getTargetSql();
        var params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(LocalDate.of(2026, 5, 1)));
        assertTrue(params.contains(LocalTime.of(9, 0)));
        assertTrue(params.contains(10L));

        ArgumentCaptor<MeetingRoomCalendar> captor = ArgumentCaptor.forClass(MeetingRoomCalendar.class);
        verify(txService).create(captor.capture(), eq(room), eq(operator), eq("k"), anyString());
        MeetingRoomCalendar saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(10L, saved.getRoomId());
        assertEquals(LocalDate.of(2026, 5, 1), saved.getCalendarDate());
        assertEquals(MeetingRoomConstants.CALENDAR_TYPE_OPEN, saved.getCalendarType());
        assertEquals(LocalTime.of(9, 0), saved.getStartTime());
        assertEquals(LocalTime.of(12, 0), saved.getEndTime());
        assertEquals("节假日开放", saved.getReason());
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void create_closedCalendar_usesIsNullForStartTimeAndAllowsNullTimes() {
        MeetingRoom room = room(10L, 1L);
        when(roomMapper.selectById(10L)).thenReturn(room);
        when(calendarMapper.selectCount(any())).thenReturn(0L);
        when(txService.create(any(MeetingRoomCalendar.class), eq(room), eq(operator), eq("k"), anyString()))
                .thenReturn(701L);

        String result = service.create(closedRequest(1L, 10L), "k");

        assertEquals("701", result);
        ArgumentCaptor<Wrapper<MeetingRoomCalendar>> wrapperCaptor = ArgumentCaptor.forClass(Wrapper.class);
        verify(calendarMapper).selectCount(wrapperCaptor.capture());
        AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) wrapperCaptor.getValue();
        wrapper.getTargetSql();
        var params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(LocalDate.of(2026, 10, 1)));
        assertTrue(params.stream().noneMatch(v -> v instanceof LocalTime));
        ArgumentCaptor<MeetingRoomCalendar> captor = ArgumentCaptor.forClass(MeetingRoomCalendar.class);
        verify(txService).create(captor.capture(), eq(room), eq(operator), eq("k"), anyString());
        MeetingRoomCalendar saved = captor.getValue();
        assertEquals(MeetingRoomConstants.CALENDAR_TYPE_CLOSED, saved.getCalendarType());
        assertNull(saved.getStartTime());
        assertNull(saved.getEndTime());
        assertEquals("年会闭馆", saved.getReason());
    }

    @Test
    void create_rejectsInvalidDateTypeAndTimeCombinations() {
        MeetingRoomCalendarUpsertRequest nullDate = openRequest(1L, 10L);
        nullDate.setCalendarDate(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(nullDate, "k"))
                .getMessage().contains("日历日期不能为空"));

        MeetingRoomCalendarUpsertRequest nullType = openRequest(1L, 10L);
        nullType.setCalendarType(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(nullType, "k"))
                .getMessage().contains("日历类型不能为空"));

        MeetingRoomCalendarUpsertRequest badType = openRequest(1L, 10L);
        badType.setCalendarType("HOLIDAY");
        assertTrue(assertThrows(ServiceException.class, () -> service.create(badType, "k"))
                .getMessage().contains("日历类型不正确：HOLIDAY"));

        MeetingRoomCalendarUpsertRequest openOnlyStart = openRequest(1L, 10L);
        openOnlyStart.setEndTime(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(openOnlyStart, "k"))
                .getMessage().contains("特殊开放开始时间与结束时间必须成对填写"));

        MeetingRoomCalendarUpsertRequest closedOnlyStart = closedRequest(1L, 10L);
        closedOnlyStart.setStartTime(LocalTime.of(9, 0));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(closedOnlyStart, "k"))
                .getMessage().contains("特殊开放开始时间与结束时间必须成对填写"));

        MeetingRoomCalendarUpsertRequest closedWithTimes = closedRequest(1L, 10L);
        closedWithTimes.setStartTime(LocalTime.of(9, 0));
        closedWithTimes.setEndTime(LocalTime.of(12, 0));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(closedWithTimes, "k"))
                .getMessage().contains("特殊关闭类型不允许填写开始时间与结束时间"));

        MeetingRoomCalendarUpsertRequest openNoTimes = openRequest(1L, 10L);
        openNoTimes.setStartTime(null);
        openNoTimes.setEndTime(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.create(openNoTimes, "k"))
                .getMessage().contains("特殊开放类型必须填写开始时间与结束时间"));

        MeetingRoomCalendarUpsertRequest openEqual = openRequest(1L, 10L);
        openEqual.setEndTime(LocalTime.of(9, 0));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(openEqual, "k"))
                .getMessage().contains("特殊开放开始时间必须早于结束时间"));

        MeetingRoomCalendarUpsertRequest openReversed = openRequest(1L, 10L);
        openReversed.setStartTime(LocalTime.of(13, 0));
        openReversed.setEndTime(LocalTime.of(12, 0));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(openReversed, "k"))
                .getMessage().contains("特殊开放开始时间必须早于结束时间"));

        verify(roomMapper, never()).selectById(any());
        verify(calendarMapper, never()).selectCount(any());
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsDuplicateClosedDayAndAtMostOneClosedCalendarPerDay() {
        when(roomMapper.selectById(10L)).thenReturn(room(10L, 1L));
        when(calendarMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.create(closedRequest(1L, 10L), "k"));

        assertTrue(ex.getMessage().contains("会议室特殊日历在该日期与开始时间已存在记录"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsForeignRoomAndReplays() {
        when(roomMapper.selectById(10L)).thenReturn(room(10L, 2L));
        assertTrue(assertThrows(ServiceException.class, () -> service.create(openRequest(1L, 10L), "k"))
                .getMessage().contains("会议室不存在或无权访问"));
        verify(calendarMapper, never()).selectCount(any());

        when(idempotencyGuard.findReplayResult(anyString(), eq("k"), anyString())).thenReturn(700L);
        assertEquals("700", service.create(openRequest(1L, 10L), "k"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 修改

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void update_delegatesPatchAndExcludesSelf() {
        MeetingRoom room = room(10L, 1L);
        MeetingRoomCalendar current = calendar(80L, 1L, 10L, LocalDate.of(2026, 5, 1),
                MeetingRoomConstants.CALENDAR_TYPE_OPEN, LocalTime.of(9, 0), LocalTime.of(12, 0), "原");
        when(calendarMapper.selectById(80L)).thenReturn(current);
        when(roomMapper.selectById(10L)).thenReturn(room);
        when(calendarMapper.selectCount(any())).thenReturn(0L);
        MeetingRoomCalendarUpsertRequest request = closedRequest(1L, 10L);
        request.setId(80L);
        request.setRoomId(10L);

        service.update(request, "k");

        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<Wrapper<MeetingRoomCalendar>> wrapperCaptor = ArgumentCaptor.forClass(Wrapper.class);
        verify(calendarMapper).selectCount(wrapperCaptor.capture());
        AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) wrapperCaptor.getValue();
        wrapper.getTargetSql();
        var params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(80L));
        assertTrue(params.stream().noneMatch(v -> v instanceof LocalTime));
        ArgumentCaptor<MeetingRoomCalendar> patchCaptor = ArgumentCaptor.forClass(MeetingRoomCalendar.class);
        verify(txService).update(eq(current), patchCaptor.capture(), eq(room), eq(operator), eq("k"), anyString());
        MeetingRoomCalendar patch = patchCaptor.getValue();
        assertEquals(LocalDate.of(2026, 10, 1), patch.getCalendarDate());
        assertEquals(MeetingRoomConstants.CALENDAR_TYPE_CLOSED, patch.getCalendarType());
        assertNull(patch.getStartTime());
        assertNull(patch.getEndTime());
        assertEquals("年会闭馆", patch.getReason());
    }

    @Test
    void update_rejectsCrossRoomForeignDuplicateAndReplays() {
        MeetingRoomCalendar current = calendar(80L, 1L, 10L, LocalDate.of(2026, 5, 1),
                MeetingRoomConstants.CALENDAR_TYPE_OPEN, LocalTime.of(9, 0), LocalTime.of(12, 0), "原");
        when(calendarMapper.selectById(80L)).thenReturn(current);
        when(roomMapper.selectById(10L)).thenReturn(room(10L, 1L));
        MeetingRoomCalendarUpsertRequest crossRoom = openRequest(1L, 11L);
        crossRoom.setId(80L);
        assertTrue(assertThrows(ServiceException.class, () -> service.update(crossRoom, "k"))
                .getMessage().contains("特殊日历不允许跨会议室调整"));

        MeetingRoomCalendarUpsertRequest request = openRequest(1L, 10L);
        request.setId(80L);
        when(calendarMapper.selectById(80L)).thenReturn(calendar(80L, 2L, 10L, LocalDate.of(2026, 5, 1),
                MeetingRoomConstants.CALENDAR_TYPE_OPEN, LocalTime.of(9, 0), LocalTime.of(12, 0), "原"));
        assertTrue(assertThrows(ServiceException.class, () -> service.update(request, "k"))
                .getMessage().contains("会议室特殊日历不存在或无权访问"));

        when(calendarMapper.selectById(80L)).thenReturn(current);
        when(calendarMapper.selectCount(any())).thenReturn(1L);
        assertTrue(assertThrows(ServiceException.class, () -> service.update(request, "k"))
                .getMessage().contains("会议室特殊日历在该日期与开始时间已存在记录"));

        when(calendarMapper.selectById(80L)).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.update(request, "k"))
                .getMessage().contains("会议室特殊日历不存在或无权访问"));

        when(idempotencyGuard.findReplayResult(anyString(), eq("k"), anyString())).thenReturn(1L);
        service.update(request, "k");
        verify(txService, never()).update(any(), any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 删除

    @Test
    void delete_delegatesAndRejectsMissingForeignAndReplay() {
        MeetingRoom room = room(10L, 1L);
        MeetingRoomCalendar current = calendar(80L, 1L, 10L, LocalDate.of(2026, 5, 1),
                MeetingRoomConstants.CALENDAR_TYPE_OPEN, LocalTime.of(9, 0), LocalTime.of(12, 0), "原");
        when(calendarMapper.selectById(80L)).thenReturn(current);
        when(roomMapper.selectById(10L)).thenReturn(room);

        service.delete(1L, 80L, "k");

        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(txService).delete(eq(current), eq(room), eq(operator), eq("k"), anyString());

        when(calendarMapper.selectById(80L)).thenReturn(calendar(80L, 2L, 10L, LocalDate.of(2026, 5, 1),
                MeetingRoomConstants.CALENDAR_TYPE_OPEN, LocalTime.of(9, 0), LocalTime.of(12, 0), "原"));
        assertTrue(assertThrows(ServiceException.class, () -> service.delete(1L, 80L, "k"))
                .getMessage().contains("会议室特殊日历不存在或无权访问"));

        when(calendarMapper.selectById(80L)).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.delete(1L, 80L, "k"))
                .getMessage().contains("会议室特殊日历不存在或无权访问"));

        when(calendarMapper.selectById(80L)).thenReturn(current);
        when(roomMapper.selectById(10L)).thenReturn(room(10L, 2L));
        assertTrue(assertThrows(ServiceException.class, () -> service.delete(1L, 80L, "k"))
                .getMessage().contains("会议室特殊日历不存在或无权访问"));

        when(roomMapper.selectById(10L)).thenReturn(room);
        when(idempotencyGuard.findReplayResult(anyString(), eq("k"), anyString())).thenReturn(1L);
        service.delete(1L, 80L, "k");
        verify(txService, org.mockito.Mockito.times(1)).delete(any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 查询

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void page_mapsRecordsAndValidatesFilters() {
        MeetingRoomCalendar row = calendar(80L, 1L, 10L, LocalDate.of(2026, 5, 1),
                MeetingRoomConstants.CALENDAR_TYPE_OPEN, LocalTime.of(9, 0), LocalTime.of(12, 0), "节假日");
        Page<MeetingRoomCalendar> source = new Page<>(1, 10);
        source.setRecords(List.of(row));
        source.setTotal(1L);
        when(calendarMapper.selectPage(any(Page.class), any())).thenReturn(source);
        MeetingRoomCalendarQuery query = new MeetingRoomCalendarQuery();
        query.setCompanyId(1L);
        query.setRoomId(10L);
        query.setCalendarType("open");
        query.setDateFrom(LocalDate.of(2026, 5, 1));
        query.setDateTo(LocalDate.of(2026, 5, 31));

        var result = service.page(query);

        assertEquals(1, result.getRecords().size());
        MeetingRoomCalendarVO vo = result.getRecords().get(0);
        assertEquals("80", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("10", vo.getRoomId());
        assertEquals("2026-05-01", vo.getCalendarDate());
        assertEquals("OPEN", vo.getCalendarType());
        assertEquals("09:00:00", vo.getStartTime());
        assertEquals("12:00:00", vo.getEndTime());
        assertEquals("节假日", vo.getReason());
        assertEquals("2", vo.getCreatedBy());
        assertEquals("2026-01-02 03:04:05", vo.getCreatedAt());

        assertTrue(assertThrows(ServiceException.class, () -> service.page(new MeetingRoomCalendarQuery()))
                .getMessage().contains("缺少公司ID"));

        MeetingRoomCalendarQuery badType = new MeetingRoomCalendarQuery();
        badType.setCompanyId(1L);
        badType.setCalendarType("HOLIDAY");
        assertTrue(assertThrows(ServiceException.class, () -> service.page(badType))
                .getMessage().contains("日历类型不正确：HOLIDAY"));
    }
}
