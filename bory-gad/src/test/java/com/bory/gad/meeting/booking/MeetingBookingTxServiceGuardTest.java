package com.bory.gad.meeting.booking;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.booking.constants.MeetingBookingConstants;
import com.bory.gad.meeting.booking.domain.MeetingBooking;
import com.bory.gad.meeting.booking.domain.MeetingBookingRoom;
import com.bory.gad.meeting.booking.mapper.MeetingBookingMapper;
import com.bory.gad.meeting.booking.mapper.MeetingBookingRoomMapper;
import com.bory.gad.meeting.booking.service.impl.MeetingBookingTxService;
import com.bory.gad.meeting.booking.service.impl.MeetingRoomAvailabilityChecker;
import com.bory.gad.meeting.booking.service.impl.MeetingReviewHistoryRecorder;
import com.bory.gad.meeting.room.domain.MeetingRoom;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
 * 会议预约写事务守卫：并发锁按会议室集合调用、逐会议室校验与冲突快照落库、
 * 唯一键冲突翻译、提交/审核通过重跑时间冲突检查、审核拒绝/退回流转、
 * 取消/完成 CAS 与审计/审核历史/幂等记录同事务。
 */
class MeetingBookingTxServiceGuardTest extends MeetingBookingGuardTestBase {

    private static final String BIZ = MeetingBookingConstants.BIZ_BOOKING;

    private MeetingBookingMapper bookingMapper;

    private MeetingBookingRoomMapper bookingRoomMapper;

    private MeetingRoomAvailabilityChecker availabilityChecker;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private MeetingReviewHistoryRecorder historyRecorder;

    private MeetingBookingTxService txService;

    private final LocalDateTime start = LocalDateTime.of(2026, 12, 21, 9, 0);

    private final LocalDateTime end = LocalDateTime.of(2026, 12, 21, 11, 0);

    @BeforeEach
    void setUp() {
        bookingMapper = mock(MeetingBookingMapper.class);
        bookingRoomMapper = mock(MeetingBookingRoomMapper.class);
        availabilityChecker = mock(MeetingRoomAvailabilityChecker.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        historyRecorder = mock(MeetingReviewHistoryRecorder.class);
        txService = new MeetingBookingTxService(bookingMapper, bookingRoomMapper, availabilityChecker,
                auditTrail, idempotencyGuard, historyRecorder);
        when(bookingMapper.update(isNull(), any())).thenReturn(1);
        when(bookingRoomMapper.update(isNull(), any())).thenReturn(1);
        when(availabilityChecker.lockRoomsForUpdate(any(), any())).thenReturn(List.of(5L));
        when(availabilityChecker.loadAndVerifyRoom(any(), any(), any(), any(), any(), any(), anyString()))
                .thenAnswer(invocation -> {
                    MeetingRoom room = realRoom();
                    room.setId(invocation.getArgument(1));
                    return room;
                });
        when(availabilityChecker.checkConflictsAndBuildSnapshot(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn("{\"hasConflict\":false}");
    }

    private MeetingRoom realRoom() {
        MeetingRoom room = new MeetingRoom();
        room.setId(5L);
        room.setCompanyId(1L);
        room.setRoomName("一号会议室");
        room.setLocationId(7L);
        room.setCapacity(10);
        room.setOpenStatus("OPEN");
        room.setRoomStatus("AVAILABLE");
        return room;
    }

    private MeetingBooking booking(Long id, String status) {
        MeetingBooking booking = new MeetingBooking();
        booking.setId(id);
        booking.setCompanyId(1L);
        booking.setBookingNo("GAD-MB000001");
        booking.setBookingType("FIXED");
        booking.setApplicantId(2L);
        booking.setMeetingSubject("周例会");
        booking.setMeetingMode("OFFLINE");
        booking.setExpectedAttendeeCount(8);
        booking.setStartAt(start);
        booking.setEndAt(end);
        booking.setRecurrenceType("NONE");
        booking.setStatus(status);
        return booking;
    }

    private MeetingBookingRoom roomRow(Long id, Long bookingId, Long roomId, Long layoutId, Integer capacity) {
        MeetingBookingRoom room = new MeetingBookingRoom();
        room.setId(id);
        room.setBookingId(bookingId);
        room.setRoomId(roomId);
        room.setLayoutId(layoutId);
        room.setExpectedCapacity(capacity);
        room.setStartAt(start);
        room.setEndAt(end);
        room.setStatus("PENDING");
        return room;
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_locksVerifiesChecksConflictAndPersists() {
        MeetingBooking booking = booking(null, "DRAFT");
        MeetingBookingRoom room = roomRow(null, null, 5L, 9L, 6);
        when(bookingMapper.insert(any(MeetingBooking.class))).thenAnswer(invocation -> {
            MeetingBooking entity = invocation.getArgument(0);
            entity.setId(88L);
            return 1;
        });

        Long result = txService.create(booking, List.of(room), operator, "key", "fp");

        assertEquals(88L, result);
        verify(availabilityChecker).lockRoomsForUpdate(eq(1L), eq(Set.of(5L)));
        verify(availabilityChecker).loadAndVerifyRoom(1L, 5L, 9L, 6, start, end, "预约会议室");
        verify(availabilityChecker).checkConflictsAndBuildSnapshot(eq(1L), eq(5L), eq(start), eq(end),
                isNull(), isNull(), any(LocalDateTime.class));
        assertNotNull(room.getConflictSnapshot());
        assertEquals(88L, room.getBookingId());
        assertEquals("PENDING", room.getStatus());
        assertNotNull(room.getCreatedAt());
        assertNotNull(booking.getCreatedAt());
        assertNotNull(booking.getUpdatedAt());
        verify(bookingRoomMapper).insert(room);
        verify(auditTrail).logStatus(1L, BIZ, 88L, "BUSINESS", null, "DRAFT", "CREATE", operator, "周例会");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 88L, 1L, 2L);
    }

    @Test
    void create_rejectsEmptyRoomsAndTranslatesUniqueConflicts() {
        MeetingBooking booking = booking(null, "DRAFT");
        assertTrue(assertThrows(ServiceException.class,
                () -> txService.create(booking, List.of(), operator, "key", "fp"))
                .getMessage().contains("预约会议室明细不能为空"));

        when(bookingMapper.insert(any(MeetingBooking.class))).thenThrow(new DuplicateKeyException("dup"));
        MeetingBookingRoom room = roomRow(null, null, 5L, null, null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(booking, List.of(room), operator, "key", "fp"));
        assertTrue(ex.getMessage().contains("会议预约编号已存在"));
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());

        MeetingBookingRoom room2 = roomRow(null, null, 5L, null, null);
        when(bookingMapper.insert(any(MeetingBooking.class))).thenAnswer(invocation -> {
            MeetingBooking entity = invocation.getArgument(0);
            entity.setId(89L);
            return 1;
        });
        when(bookingRoomMapper.insert(any(MeetingBookingRoom.class))).thenThrow(new DuplicateKeyException("dup"));
        ServiceException dupRoom = assertThrows(ServiceException.class,
                () -> txService.create(booking, List.of(room2), operator, "key", "fp"));
        assertTrue(dupRoom.getMessage().contains("同一会议室内存在重复时段的预约明细"));
    }

    // ------------------------------------------------------------ 编辑

    @Test
    void update_replacesRoomsAndLocksOldAndNewRooms() {
        MeetingBooking current = booking(9L, "DRAFT");
        MeetingBooking patch = booking(9L, "DRAFT");
        MeetingBookingRoom existing = roomRow(31L, 9L, 6L, null, 4);
        MeetingBookingRoom fresh = roomRow(null, null, 5L, 9L, 6);

        txService.update(current, patch, List.of(existing), List.of(fresh), operator, "key", "fp");

        verify(availabilityChecker).lockRoomsForUpdate(eq(1L), eq(Set.of(5L, 6L)));
        verify(availabilityChecker).loadAndVerifyRoom(1L, 5L, 9L, 6, start, end, "预约会议室");
        verify(availabilityChecker).checkConflictsAndBuildSnapshot(eq(1L), eq(5L), eq(start), eq(end),
                eq(9L), isNull(), any(LocalDateTime.class));
        verify(bookingMapper).update(isNull(), any());
        verify(bookingRoomMapper).delete(any());
        verify(bookingRoomMapper).insert(fresh);
        assertEquals(9L, fresh.getBookingId());
        assertEquals("PENDING", fresh.getStatus());
        verify(auditTrail).logStatus(1L, BIZ, 9L, "BUSINESS", "DRAFT", "DRAFT", "UPDATE", operator, "编辑会议预约");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 9L, 1L, 2L);
    }

    @Test
    void update_keepsExistingRowsWhenNewRoomsNullAndRefreshesSnapshot() {
        MeetingBooking current = booking(9L, "DRAFT");
        MeetingBooking patch = booking(9L, "DRAFT");
        MeetingBookingRoom existing = roomRow(31L, 9L, 6L, null, 4);

        txService.update(current, patch, List.of(existing), null, operator, "key", "fp");

        verify(availabilityChecker).lockRoomsForUpdate(eq(1L), eq(Set.of(6L)));
        verify(availabilityChecker).loadAndVerifyRoom(1L, 6L, null, 4, start, end, "预约会议室");
        verify(availabilityChecker).checkConflictsAndBuildSnapshot(eq(1L), eq(6L), eq(start), eq(end),
                eq(9L), isNull(), any(LocalDateTime.class));
        assertNotNull(existing.getConflictSnapshot());
        verify(bookingRoomMapper, never()).delete(any());
        verify(bookingRoomMapper, never()).insert(any(MeetingBookingRoom.class));
        verify(bookingRoomMapper).update(isNull(), any());
        verify(idempotencyGuard).record(BIZ, "key", "fp", 9L, 1L, 2L);
    }

    @Test
    void update_casZeroRowsThrowsConflict() {
        when(bookingMapper.update(isNull(), any())).thenReturn(0);
        MeetingBooking current = booking(9L, "DRAFT");
        MeetingBooking patch = booking(9L, "DRAFT");
        MeetingBookingRoom existing = roomRow(31L, 9L, 6L, null, 4);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.update(current, patch, List.of(existing), null, operator, "key", "fp"));
        assertTrue(ex.getMessage().contains("会议预约已被他人修改或删除"));
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    // ------------------------------------------------------------ 提交

    @Test
    void submit_relocksRechecksConflictsAndWritesSnapshot() {
        MeetingBooking current = booking(9L, "DRAFT");
        MeetingBookingRoom room = roomRow(31L, 9L, 5L, 9L, 6);

        txService.submit(current, List.of(room), operator, "key", "fp");

        verify(availabilityChecker).lockRoomsForUpdate(eq(1L), eq(Set.of(5L)));
        verify(availabilityChecker).loadAndVerifyRoom(1L, 5L, 9L, 6, start, end, "预约会议室");
        verify(availabilityChecker).checkConflictsAndBuildSnapshot(eq(1L), eq(5L), eq(start), eq(end),
                eq(9L), isNull(), any(LocalDateTime.class));
        assertNotNull(room.getConflictSnapshot());
        verify(bookingRoomMapper).update(isNull(), any());
        verify(bookingMapper).update(isNull(), any());
        verify(auditTrail).logStatus(1L, BIZ, 9L, "BUSINESS", "DRAFT", "SUBMITTED", "SUBMIT", operator,
                "提交会议预约");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 9L, 1L, 2L);
    }

    @Test
    void submit_conflictThrowsAndDoesNotUpdateBooking() {
        when(availabilityChecker.checkConflictsAndBuildSnapshot(any(), any(), any(), any(), any(), any(), any()))
                .thenThrow(new ServiceException("会议室在所选时段已被占用"));
        MeetingBooking current = booking(9L, "DRAFT");
        MeetingBookingRoom room = roomRow(31L, 9L, 5L, null, null);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.submit(current, List.of(room), operator, "key", "fp"));
        assertTrue(ex.getMessage().contains("已被占用"));
        verify(bookingMapper, never()).update(isNull(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    // ------------------------------------------------------------ 审核

    @Test
    void reviewApproved_relocksRechecksAndAppendsHistory() {
        MeetingBooking current = booking(9L, "SUBMITTED");
        MeetingBookingRoom room = roomRow(31L, 9L, 5L, 9L, 6);

        txService.review(current, List.of(room), "APPROVED", "同意", 50L, operator, "key", "fp");

        verify(availabilityChecker).lockRoomsForUpdate(eq(1L), eq(Set.of(5L)));
        verify(availabilityChecker).loadAndVerifyRoom(1L, 5L, 9L, 6, start, end, "预约会议室");
        verify(availabilityChecker).checkConflictsAndBuildSnapshot(eq(1L), eq(5L), eq(start), eq(end),
                eq(9L), isNull(), any(LocalDateTime.class));
        assertNotNull(room.getConflictSnapshot());
        verify(bookingRoomMapper).update(isNull(), any());
        verify(bookingMapper).update(isNull(), any());
        verify(auditTrail).logStatus(1L, BIZ, 9L, "BUSINESS", "SUBMITTED", "CONFIRMED", "REVIEW", operator, "同意");
        verify(historyRecorder).append(eq(1L), eq("BOOKING"), eq(9L), eq("APPROVED"), eq(operator),
                eq("同意"), eq(50L), any(LocalDateTime.class));
        verify(idempotencyGuard).record(BIZ, "key", "fp", 9L, 1L, 2L);
    }

    @Test
    void reviewRejected_releasesOccupancyAndAppendsHistory() {
        MeetingBooking current = booking(9L, "SUBMITTED");
        MeetingBookingRoom room = roomRow(31L, 9L, 5L, null, null);

        txService.review(current, List.of(room), "REJECTED", "拒绝", null, operator, "key", "fp");

        verify(availabilityChecker).lockRoomsForUpdate(eq(1L), eq(Set.of(5L)));
        verify(availabilityChecker, never()).loadAndVerifyRoom(any(), any(), any(), any(), any(), any(), anyString());
        verify(availabilityChecker, never()).checkConflictsAndBuildSnapshot(any(), any(), any(), any(),
                any(), any(), any());
        verify(bookingRoomMapper).update(isNull(), any());
        verify(bookingMapper).update(isNull(), any());
        verify(auditTrail).logStatus(1L, BIZ, 9L, "BUSINESS", "SUBMITTED", "REJECTED", "REVIEW", operator, "拒绝");
        verify(historyRecorder).append(eq(1L), eq("BOOKING"), eq(9L), eq("REJECTED"), eq(operator),
                eq("拒绝"), isNull(), any(LocalDateTime.class));
    }

    @Test
    void reviewReturned_movesBackToDraftAndResetsRoomsPending() {
        MeetingBooking current = booking(9L, "SUBMITTED");
        MeetingBookingRoom room = roomRow(31L, 9L, 5L, null, null);

        txService.review(current, List.of(room), "RETURNED", "补充资料", null, operator, "key", "fp");

        verify(bookingRoomMapper).update(isNull(), any());
        verify(bookingMapper).update(isNull(), any());
        verify(auditTrail).logStatus(1L, BIZ, 9L, "BUSINESS", "SUBMITTED", "DRAFT", "REVIEW", operator, "补充资料");
        verify(historyRecorder).append(eq(1L), eq("BOOKING"), eq(9L), eq("RETURNED"), eq(operator),
                eq("补充资料"), isNull(), any(LocalDateTime.class));
        verify(idempotencyGuard).record(BIZ, "key", "fp", 9L, 1L, 2L);
    }

    @Test
    void review_casZeroRowsThrows() {
        when(bookingMapper.update(isNull(), any())).thenReturn(0);
        MeetingBooking current = booking(9L, "SUBMITTED");
        MeetingBookingRoom room = roomRow(31L, 9L, 5L, null, null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.review(current, List.of(room), "REJECTED", "拒绝", null, operator, "key", "fp"));
        assertTrue(ex.getMessage().contains("会议预约已被他人修改或删除"));
    }

    // ------------------------------------------------------------ 取消 / 完成

    @Test
    void cancel_locksRoomsUpdatesBookingAndCancelsRooms() {
        MeetingBooking current = booking(9L, "CONFIRMED");
        MeetingBookingRoom room = roomRow(31L, 9L, 5L, null, null);

        txService.cancel(current, List.of(room), "会议室冲突", operator, "key", "fp");

        verify(availabilityChecker).lockRoomsForUpdate(eq(1L), eq(Set.of(5L)));
        verify(bookingMapper).update(isNull(), any());
        verify(bookingRoomMapper).update(isNull(), any());
        verify(auditTrail).logStatus(1L, BIZ, 9L, "BUSINESS", "CONFIRMED", "CANCELLED", "CANCEL", operator,
                "会议室冲突");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 9L, 1L, 2L);

        when(bookingMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.cancel(current, List.of(room), "会议室冲突", operator, "key", "fp"));
        assertTrue(ex.getMessage().contains("会议预约已被他人修改或删除"));
    }

    @Test
    void complete_casOnlyFromConfirmed() {
        MeetingBooking current = booking(9L, "CONFIRMED");

        txService.complete(current, "按时完成", operator, "key", "fp");

        verify(bookingMapper).update(isNull(), any());
        verify(auditTrail).logStatus(1L, BIZ, 9L, "BUSINESS", "CONFIRMED", "COMPLETED", "COMPLETE", operator,
                "按时完成");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 9L, 1L, 2L);

        when(bookingMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.complete(current, "按时完成", operator, "key", "fp"));
        assertTrue(ex.getMessage().contains("会议预约已被他人修改或删除"));
    }

    @Test
    void create_fillsExpectedCapacityFromBookingWhenRoomCapacityMissing() {
        MeetingBooking booking = booking(null, "DRAFT");
        MeetingBookingRoom room = roomRow(null, null, 5L, null, null);
        when(bookingMapper.insert(any(MeetingBooking.class))).thenAnswer(invocation -> {
            MeetingBooking entity = invocation.getArgument(0);
            entity.setId(90L);
            return 1;
        });

        txService.create(booking, List.of(room), operator, "key", "fp");

        verify(availabilityChecker).loadAndVerifyRoom(1L, 5L, null, 8, start, end, "预约会议室");
        assertEquals(8, room.getExpectedCapacity());
        assertNull(room.getId());
    }
}
