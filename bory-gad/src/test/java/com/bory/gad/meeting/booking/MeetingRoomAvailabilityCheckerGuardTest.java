package com.bory.gad.meeting.booking;

import com.bory.common.exception.ServiceException;
import com.bory.gad.meeting.booking.mapper.MeetingArrangementRoomMapper;
import com.bory.gad.meeting.booking.mapper.MeetingBookingRoomMapper;
import com.bory.gad.meeting.booking.service.impl.MeetingRoomAvailabilityChecker;
import com.bory.gad.meeting.room.constants.MeetingRoomConstants;
import com.bory.gad.meeting.room.domain.MeetingRoom;
import com.bory.gad.meeting.room.domain.MeetingRoomCalendar;
import com.bory.gad.meeting.room.domain.MeetingRoomLayout;
import com.bory.gad.meeting.room.domain.MeetingRoomOpening;
import com.bory.gad.meeting.room.mapper.MeetingRoomCalendarMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomLayoutMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomOpeningMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 会议室可预约性/时间冲突/并发行锁校验守卫：
 * 房间存在与同公司、开放与状态、容量上限（max_capacity 优先）、布局归属与启用、
 * 常规开放时段 + 特殊日历（CLOSED 拦截/OPEN 覆盖/无配置 24 小时兜底）、跨天切片、
 * 预约与安排双向冲突检查与快照返回、按 room_id 升序加锁。
 */
class MeetingRoomAvailabilityCheckerGuardTest extends MeetingBookingGuardTestBase {

    private MeetingRoomMapper roomMapper;

    private MeetingRoomLayoutMapper layoutMapper;

    private MeetingRoomOpeningMapper openingMapper;

    private MeetingRoomCalendarMapper calendarMapper;

    private MeetingBookingRoomMapper bookingRoomMapper;

    private MeetingArrangementRoomMapper arrangementRoomMapper;

    private MeetingRoomAvailabilityChecker checker;

    private final LocalDate date = LocalDate.of(2026, 12, 21);

    private final LocalDateTime start = date.atTime(9, 0);

    private final LocalDateTime end = date.atTime(11, 0);

    @BeforeEach
    void setUp() {
        roomMapper = mock(MeetingRoomMapper.class);
        layoutMapper = mock(MeetingRoomLayoutMapper.class);
        openingMapper = mock(MeetingRoomOpeningMapper.class);
        calendarMapper = mock(MeetingRoomCalendarMapper.class);
        bookingRoomMapper = mock(MeetingBookingRoomMapper.class);
        arrangementRoomMapper = mock(MeetingArrangementRoomMapper.class);
        checker = new MeetingRoomAvailabilityChecker(roomMapper, layoutMapper, openingMapper,
                calendarMapper, bookingRoomMapper, arrangementRoomMapper);
    }

    private MeetingRoom room() {
        MeetingRoom room = new MeetingRoom();
        room.setId(5L);
        room.setCompanyId(1L);
        room.setRoomName("一号会议室");
        room.setLocationId(7L);
        room.setCapacity(10);
        room.setMaxCapacity(20);
        room.setOpenStatus(MeetingRoomConstants.OPEN_STATUS_OPEN);
        room.setRoomStatus(MeetingRoomConstants.ROOM_STATUS_AVAILABLE);
        return room;
    }

    private MeetingRoomOpening opening(int weekday, LocalTime startTime, LocalTime endTime, int isOpen) {
        MeetingRoomOpening opening = new MeetingRoomOpening();
        opening.setId(31L);
        opening.setRoomId(5L);
        opening.setWeekday(weekday);
        opening.setStartTime(startTime);
        opening.setEndTime(endTime);
        opening.setIsOpen(isOpen);
        return opening;
    }

    private MeetingRoomCalendar calendar(String type, LocalTime startTime, LocalTime endTime) {
        MeetingRoomCalendar calendar = new MeetingRoomCalendar();
        calendar.setId(41L);
        calendar.setRoomId(5L);
        calendar.setCalendarDate(date);
        calendar.setCalendarType(type);
        calendar.setStartTime(startTime);
        calendar.setEndTime(endTime);
        return calendar;
    }

    private void stubNoCalendarAndOpening() {
        when(openingMapper.selectCount(any())).thenReturn(1L);
        when(calendarMapper.selectList(any())).thenReturn(List.of());
        when(openingMapper.selectList(any())).thenReturn(List.of(
                opening(date.getDayOfWeek().getValue(), LocalTime.of(8, 0), LocalTime.of(18, 0), 1)));
    }

    // ------------------------------------------------------------ 加锁

    @Test
    @SuppressWarnings("unchecked")
    void lockRoomsForUpdate_sortsDistinctIdsAndLocks() {
        when(bookingRoomMapper.lockRoomsForUpdate(eq(1L), any())).thenReturn(List.of(2L, 5L));

        List<Long> locked = checker.lockRoomsForUpdate(1L, List.of(5L, 2L, 5L));

        assertEquals(List.of(2L, 5L), locked);
        verify(bookingRoomMapper).lockRoomsForUpdate(eq(1L), eq(List.of(2L, 5L)));
    }

    @Test
    @SuppressWarnings("unchecked")
    void lockRoomsForUpdate_rejectsMissingRoom() {
        when(bookingRoomMapper.lockRoomsForUpdate(eq(1L), any())).thenReturn(List.of(2L));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> checker.lockRoomsForUpdate(1L, List.of(2L, 5L)));
        assertTrue(ex.getMessage().contains("会议室不存在或无权访问"));
    }

    @Test
    void lockRoomsForUpdate_rejectsEmpty() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> checker.lockRoomsForUpdate(1L, List.of()));
        assertTrue(ex.getMessage().contains("会议室不能为空"));
        verify(bookingRoomMapper, never()).lockRoomsForUpdate(any(), any());
    }

    // ------------------------------------------------------------ 房间校验

    @Test
    void loadAndVerifyRoom_success() {
        when(roomMapper.selectById(5L)).thenReturn(room());
        stubNoCalendarAndOpening();

        MeetingRoom result = checker.loadAndVerifyRoom(1L, 5L, null, 15, start, end, "预约会议室");

        assertEquals(5L, result.getId());
    }

    @Test
    void loadAndVerifyRoom_rejectsMissingOrCrossCompanyRoom() {
        when(roomMapper.selectById(5L)).thenReturn(null);
        ServiceException missing = assertThrows(ServiceException.class,
                () -> checker.loadAndVerifyRoom(1L, 5L, null, 5, start, end, "预约会议室"));
        assertTrue(missing.getMessage().contains("会议室不存在或无权访问"));

        MeetingRoom other = room();
        other.setCompanyId(2L);
        when(roomMapper.selectById(5L)).thenReturn(other);
        ServiceException cross = assertThrows(ServiceException.class,
                () -> checker.loadAndVerifyRoom(1L, 5L, null, 5, start, end, "预约会议室"));
        assertTrue(cross.getMessage().contains("会议室不存在或无权访问"));
    }

    @Test
    void loadAndVerifyRoom_rejectsClosedOpenStatusAndUnavailableRoomStatus() {
        MeetingRoom closed = room();
        closed.setOpenStatus(MeetingRoomConstants.OPEN_STATUS_CLOSED);
        when(roomMapper.selectById(5L)).thenReturn(closed);
        ServiceException ex1 = assertThrows(ServiceException.class,
                () -> checker.loadAndVerifyRoom(1L, 5L, null, 5, start, end, "预约会议室"));
        assertTrue(ex1.getMessage().contains("会议室未开放"));

        MeetingRoom maintenance = room();
        maintenance.setRoomStatus(MeetingRoomConstants.ROOM_STATUS_MAINTENANCE);
        when(roomMapper.selectById(5L)).thenReturn(maintenance);
        ServiceException ex2 = assertThrows(ServiceException.class,
                () -> checker.loadAndVerifyRoom(1L, 5L, null, 5, start, end, "预约会议室"));
        assertTrue(ex2.getMessage().contains("会议室当前状态不可用"));
    }

    @Test
    void loadAndVerifyRoom_capacityUsesMaxCapacityThenFallsBackToCapacity() {
        when(roomMapper.selectById(5L)).thenReturn(room());
        stubNoCalendarAndOpening();
        // max_capacity=20 允许 20 人
        assertNotNull(checker.loadAndVerifyRoom(1L, 5L, null, 20, start, end, "预约会议室"));
        // 超过 max_capacity 拒绝
        ServiceException overMax = assertThrows(ServiceException.class,
                () -> checker.loadAndVerifyRoom(1L, 5L, null, 21, start, end, "预约会议室"));
        assertTrue(overMax.getMessage().contains("容量不足"));

        MeetingRoom noMax = room();
        noMax.setMaxCapacity(null);
        when(roomMapper.selectById(5L)).thenReturn(noMax);
        ServiceException overCapacity = assertThrows(ServiceException.class,
                () -> checker.loadAndVerifyRoom(1L, 5L, null, 11, start, end, "预约会议室"));
        assertTrue(overCapacity.getMessage().contains("容量不足"));
        assertNotNull(checker.loadAndVerifyRoom(1L, 5L, null, 10, start, end, "预约会议室"));
    }

    @Test
    void loadAndVerifyRoom_validatesLayoutOwnershipAndStatus() {
        when(roomMapper.selectById(5L)).thenReturn(room());
        stubNoCalendarAndOpening();

        MeetingRoomLayout layout = new MeetingRoomLayout();
        layout.setId(9L);
        layout.setRoomId(6L);
        layout.setStatus(MeetingRoomConstants.STATUS_ACTIVE);
        when(layoutMapper.selectById(9L)).thenReturn(layout);
        ServiceException wrongRoom = assertThrows(ServiceException.class,
                () -> checker.loadAndVerifyRoom(1L, 5L, 9L, 5, start, end, "预约会议室"));
        assertTrue(wrongRoom.getMessage().contains("布局不存在或不属于该会议室"));

        layout.setRoomId(5L);
        layout.setStatus("INACTIVE");
        when(layoutMapper.selectById(9L)).thenReturn(layout);
        ServiceException inactive = assertThrows(ServiceException.class,
                () -> checker.loadAndVerifyRoom(1L, 5L, 9L, 5, start, end, "预约会议室"));
        assertTrue(inactive.getMessage().contains("布局已停用"));

        layout.setStatus(MeetingRoomConstants.STATUS_ACTIVE);
        when(layoutMapper.selectById(9L)).thenReturn(layout);
        assertNotNull(checker.loadAndVerifyRoom(1L, 5L, 9L, 5, start, end, "预约会议室"));
    }

    @Test
    void loadAndVerifyRoom_rejectsInvalidTimeRange() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> checker.loadAndVerifyRoom(1L, 5L, null, 5, end, start, "预约会议室"));
        assertTrue(ex.getMessage().contains("使用时间不合法"));
    }

    // ------------------------------------------------------------ 开放时段 / 特殊日历

    @Test
    void loadAndVerifyRoom_regularOpeningCoversSlice() {
        when(roomMapper.selectById(5L)).thenReturn(room());
        stubNoCalendarAndOpening();
        assertNotNull(checker.loadAndVerifyRoom(1L, 5L, null, 5, start, end, "预约会议室"));
        verify(openingMapper).selectList(any());
    }

    @Test
    void loadAndVerifyRoom_rejectsOutsideRegularOpening() {
        when(roomMapper.selectById(5L)).thenReturn(room());
        when(openingMapper.selectCount(any())).thenReturn(1L);
        when(calendarMapper.selectList(any())).thenReturn(List.of());
        when(openingMapper.selectList(any())).thenReturn(List.of(
                opening(date.getDayOfWeek().getValue(), LocalTime.of(13, 0), LocalTime.of(18, 0), 1)));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> checker.loadAndVerifyRoom(1L, 5L, null, 5, start, end, "预约会议室"));
        assertTrue(ex.getMessage().contains("不在开放时段内"));
    }

    @Test
    void loadAndVerifyRoom_regularOpeningClosedFlagIsIgnored() {
        when(roomMapper.selectById(5L)).thenReturn(room());
        when(openingMapper.selectCount(any())).thenReturn(1L);
        when(calendarMapper.selectList(any())).thenReturn(List.of());
        when(openingMapper.selectList(any())).thenReturn(List.of(
                opening(date.getDayOfWeek().getValue(), LocalTime.of(8, 0), LocalTime.of(18, 0), 0)));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> checker.loadAndVerifyRoom(1L, 5L, null, 5, start, end, "预约会议室"));
        assertTrue(ex.getMessage().contains("不在开放时段内"));
    }

    @Test
    void loadAndVerifyRoom_noRegularConfigTreatedAsAllDayOpen() {
        MeetingRoom room = room();
        when(roomMapper.selectById(5L)).thenReturn(room);
        when(openingMapper.selectCount(any())).thenReturn(0L);
        when(calendarMapper.selectList(any())).thenReturn(List.of());
        LocalDateTime lateStart = date.atTime(23, 0);
        LocalDateTime lateEnd = date.atTime(23, 30);
        assertNotNull(checker.loadAndVerifyRoom(1L, 5L, null, 5, lateStart, lateEnd, "预约会议室"));
        verify(openingMapper, never()).selectList(any());
    }

    @Test
    void loadAndVerifyRoom_closedCalendarRejectsEvenWhenRegularOpeningCovers() {
        when(roomMapper.selectById(5L)).thenReturn(room());
        when(openingMapper.selectCount(any())).thenReturn(1L);
        when(calendarMapper.selectList(any())).thenReturn(List.of(
                calendar(MeetingRoomConstants.CALENDAR_TYPE_CLOSED, null, null)));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> checker.loadAndVerifyRoom(1L, 5L, null, 5, start, end, "预约会议室"));
        assertTrue(ex.getMessage().contains("特殊关闭"));
    }

    @Test
    void loadAndVerifyRoom_closedCalendarPartialOverlapRejectsOnlyOverlappingSlice() {
        when(roomMapper.selectById(5L)).thenReturn(room());
        when(openingMapper.selectCount(any())).thenReturn(1L);
        when(calendarMapper.selectList(any())).thenReturn(List.of(
                calendar(MeetingRoomConstants.CALENDAR_TYPE_CLOSED, LocalTime.of(10, 0), LocalTime.of(10, 30))));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> checker.loadAndVerifyRoom(1L, 5L, null, 5, start, end, "预约会议室"));
        assertTrue(ex.getMessage().contains("特殊关闭"));
    }

    @Test
    void loadAndVerifyRoom_openCalendarOverridesRegularOpening() {
        when(roomMapper.selectById(5L)).thenReturn(room());
        when(openingMapper.selectCount(any())).thenReturn(1L);
        when(calendarMapper.selectList(any())).thenReturn(List.of(
                calendar(MeetingRoomConstants.CALENDAR_TYPE_OPEN, LocalTime.of(8, 0), LocalTime.of(12, 0))));
        assertNotNull(checker.loadAndVerifyRoom(1L, 5L, null, 5, start, end, "预约会议室"));
        verify(openingMapper, never()).selectList(any());

        when(calendarMapper.selectList(any())).thenReturn(List.of(
                calendar(MeetingRoomConstants.CALENDAR_TYPE_OPEN, LocalTime.of(10, 0), LocalTime.of(12, 0))));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> checker.loadAndVerifyRoom(1L, 5L, null, 5, start, end, "预约会议室"));
        assertTrue(ex.getMessage().contains("不在开放时段内"));
    }

    @Test
    void loadAndVerifyRoom_splitsMultiDaySlicesIncludingMidnightEnd() {
        LocalDate nextDate = date.plusDays(1);
        MeetingRoom room = room();
        when(roomMapper.selectById(5L)).thenReturn(room);
        when(openingMapper.selectCount(any())).thenReturn(0L);
        List<MeetingRoomCalendar> calendars = new ArrayList<>();
        MeetingRoomCalendar openToday = calendar(MeetingRoomConstants.CALENDAR_TYPE_OPEN, null, null);
        MeetingRoomCalendar openNext = calendar(MeetingRoomConstants.CALENDAR_TYPE_OPEN, null, null);
        openNext.setCalendarDate(nextDate);
        calendars.add(openToday);
        calendars.add(openNext);
        when(calendarMapper.selectList(any())).thenAnswer(invocation -> calendars);

        // 结束时间恰为次日 00:00：归并到前一天 23:00-24:00 单个切片（不额外查次日日历）
        LocalDateTime midnightEnd = nextDate.atStartOfDay();
        assertNotNull(checker.loadAndVerifyRoom(1L, 5L, null, 5, date.atTime(23, 0), midnightEnd, "预约会议室"));
        assertEquals(1, org.mockito.Mockito.mockingDetails(calendarMapper).getInvocations().stream()
                .filter(inv -> inv.getMethod().getName().equals("selectList")).count());

        // 跨到次日 01:00：按自然日拆为 2 个切片，各查一次日历覆盖
        LocalDateTime multiStart = date.atTime(23, 0);
        LocalDateTime multiEnd = nextDate.atTime(1, 0);
        assertNotNull(checker.loadAndVerifyRoom(1L, 5L, null, 5, multiStart, multiEnd, "预约会议室"));
        assertEquals(3, org.mockito.Mockito.mockingDetails(calendarMapper).getInvocations().stream()
                .filter(inv -> inv.getMethod().getName().equals("selectList")).count());
    }

    @Test
    void loadAndVerifyRoom_rejectsExcessiveSpan() {
        when(roomMapper.selectById(5L)).thenReturn(room());
        when(openingMapper.selectCount(any())).thenReturn(0L);
        when(calendarMapper.selectList(any())).thenReturn(List.of(
                calendar(MeetingRoomConstants.CALENDAR_TYPE_OPEN, null, null)));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> checker.loadAndVerifyRoom(1L, 5L, null, 5, date.atStartOfDay(),
                        date.plusDays(400).atStartOfDay(), "预约会议室"));
        assertTrue(ex.getMessage().contains("跨度过大"));
    }

    // ------------------------------------------------------------ 冲突检查

    @Test
    void checkConflictsAndBuildSnapshot_successWritesSnapshotJson() {
        LocalDateTime checkedAt = LocalDateTime.of(2026, 12, 1, 10, 0);
        when(bookingRoomMapper.selectActiveConflictBookingRoomIds(1L, 5L, start, end, 100L))
                .thenReturn(List.of());
        when(arrangementRoomMapper.selectActiveConflictArrangementRoomIds(1L, 5L, start, end, 200L))
                .thenReturn(List.of());

        String snapshot = checker.checkConflictsAndBuildSnapshot(1L, 5L, start, end, 100L, 200L, checkedAt);

        assertNotNull(snapshot);
        assertTrue(snapshot.contains("\"hasConflict\":false"));
        assertTrue(snapshot.contains("\"roomId\":\"5\""));
        assertTrue(snapshot.contains("\"bookingConflictCount\":0"));
        assertTrue(snapshot.contains("\"arrangementConflictCount\":0"));
        assertTrue(snapshot.contains("\"excludeBookingId\":\"100\""));
        assertTrue(snapshot.contains("\"excludeArrangementId\":\"200\""));
        assertTrue(snapshot.contains("\"checkedAt\":\"2026-12-01 10:00:00\""));
    }

    @Test
    void checkConflictsAndBuildSnapshot_bookingConflictThrows() {
        when(bookingRoomMapper.selectActiveConflictBookingRoomIds(1L, 5L, start, end, null))
                .thenReturn(List.of(11L));
        when(arrangementRoomMapper.selectActiveConflictArrangementRoomIds(1L, 5L, start, end, null))
                .thenReturn(List.of());
        ServiceException ex = assertThrows(ServiceException.class,
                () -> checker.checkConflictsAndBuildSnapshot(1L, 5L, start, end, null, null, start));
        assertTrue(ex.getMessage().contains("已被占用"));
    }

    @Test
    void checkConflictsAndBuildSnapshot_arrangementConflictThrows() {
        when(bookingRoomMapper.selectActiveConflictBookingRoomIds(1L, 5L, start, end, null))
                .thenReturn(List.of());
        when(arrangementRoomMapper.selectActiveConflictArrangementRoomIds(1L, 5L, start, end, null))
                .thenReturn(List.of(21L));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> checker.checkConflictsAndBuildSnapshot(1L, 5L, start, end, null, null, start));
        assertTrue(ex.getMessage().contains("已被占用"));
    }

    @Test
    void capacityLimit_prefersMaxCapacity() {
        MeetingRoom room = room();
        assertEquals(20, checker.capacityLimit(room));
        room.setMaxCapacity(null);
        assertEquals(10, checker.capacityLimit(room));
        room.setCapacity(null);
        assertEquals(0, checker.capacityLimit(room));
        assertFalse(MeetingRoomAvailabilityChecker.activeBookingRoomStatuses().isEmpty());
        assertNotNull(MeetingRoomAvailabilityChecker.bookingRoomEntity());
        verify(roomMapper, never()).selectById(isNull());
    }
}
