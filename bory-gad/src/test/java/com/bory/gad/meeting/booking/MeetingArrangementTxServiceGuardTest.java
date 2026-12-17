package com.bory.gad.meeting.booking;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.booking.constants.MeetingBookingConstants;
import com.bory.gad.meeting.booking.domain.MeetingApplication;
import com.bory.gad.meeting.booking.domain.MeetingArrangement;
import com.bory.gad.meeting.booking.domain.MeetingArrangementRoom;
import com.bory.gad.meeting.booking.domain.MeetingBooking;
import com.bory.gad.meeting.booking.mapper.MeetingApplicationMapper;
import com.bory.gad.meeting.booking.mapper.MeetingArrangementMapper;
import com.bory.gad.meeting.booking.mapper.MeetingArrangementRoomMapper;
import com.bory.gad.meeting.booking.mapper.MeetingBookingMapper;
import com.bory.gad.meeting.booking.mapper.MeetingBookingRoomMapper;
import com.bory.gad.meeting.booking.service.impl.MeetingArrangementTxService;
import com.bory.gad.meeting.booking.service.impl.MeetingReviewHistoryRecorder;
import com.bory.gad.meeting.booking.service.impl.MeetingRoomAvailabilityChecker;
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
 * 会议安排写事务守卫：并发锁与冲突检查（排除来源预约与自身安排ID）、
 * 会议室快照落库（容量/地点/状态）、确认回写来源预约 CONFIRMED / 来源申请 ARRANGED、
 * 来源状态冲突 409、驳回释放占用、审核历史追加与幂等记录。
 */
class MeetingArrangementTxServiceGuardTest extends MeetingBookingGuardTestBase {

    private static final String BIZ = MeetingBookingConstants.BIZ_ARRANGEMENT;

    private MeetingArrangementMapper arrangementMapper;

    private MeetingArrangementRoomMapper arrangementRoomMapper;

    private MeetingBookingMapper bookingMapper;

    private MeetingBookingRoomMapper bookingRoomMapper;

    private MeetingApplicationMapper applicationMapper;

    private MeetingRoomAvailabilityChecker availabilityChecker;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private MeetingReviewHistoryRecorder historyRecorder;

    private MeetingArrangementTxService txService;

    private final LocalDateTime start = LocalDateTime.of(2026, 12, 23, 9, 0);

    private final LocalDateTime end = LocalDateTime.of(2026, 12, 23, 11, 0);

    @BeforeEach
    void setUp() {
        arrangementMapper = mock(MeetingArrangementMapper.class);
        arrangementRoomMapper = mock(MeetingArrangementRoomMapper.class);
        bookingMapper = mock(MeetingBookingMapper.class);
        bookingRoomMapper = mock(MeetingBookingRoomMapper.class);
        applicationMapper = mock(MeetingApplicationMapper.class);
        availabilityChecker = mock(MeetingRoomAvailabilityChecker.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        historyRecorder = mock(MeetingReviewHistoryRecorder.class);
        txService = new MeetingArrangementTxService(arrangementMapper, arrangementRoomMapper,
                bookingMapper, bookingRoomMapper, applicationMapper, availabilityChecker,
                auditTrail, idempotencyGuard, historyRecorder);
        when(arrangementMapper.update(isNull(), any())).thenReturn(1);
        when(arrangementRoomMapper.update(isNull(), any())).thenReturn(1);
        when(bookingMapper.update(isNull(), any())).thenReturn(1);
        when(applicationMapper.update(isNull(), any())).thenReturn(1);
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
        room.setMaxCapacity(16);
        room.setOpenStatus("OPEN");
        room.setRoomStatus("AVAILABLE");
        return room;
    }

    private MeetingArrangement arrangement(Long id, String confirmStatus, String type,
                                           Long applicationId, Long bookingId, Long arrangedBy, String remark) {
        MeetingArrangement arrangement = new MeetingArrangement();
        arrangement.setId(id);
        arrangement.setCompanyId(1L);
        arrangement.setArrangementNo("GAD-MAR000001");
        arrangement.setArrangementType(type);
        arrangement.setApplicationId(applicationId);
        arrangement.setBookingId(bookingId);
        arrangement.setArrangedBy(arrangedBy);
        arrangement.setConfirmStatus(confirmStatus);
        arrangement.setRemark(remark);
        return arrangement;
    }

    private MeetingArrangementRoom roomRow(Long id, Long arrangementId, Long roomId, Long layoutId) {
        MeetingArrangementRoom room = new MeetingArrangementRoom();
        room.setId(id);
        room.setArrangementId(arrangementId);
        room.setRoomId(roomId);
        room.setLayoutId(layoutId);
        room.setStartAt(start);
        room.setEndAt(end);
        room.setStatus("ARRANGED");
        return room;
    }

    private MeetingBooking booking(Long id, String status, Long applicantId) {
        MeetingBooking booking = new MeetingBooking();
        booking.setId(id);
        booking.setCompanyId(1L);
        booking.setBookingNo("GAD-MB000001");
        booking.setApplicantId(applicantId);
        booking.setStatus(status);
        return booking;
    }

    private MeetingApplication application(Long id, String status, Long organizerId) {
        MeetingApplication application = new MeetingApplication();
        application.setId(id);
        application.setCompanyId(1L);
        application.setApplicationNo("GAD-MA000001");
        application.setOrganizerId(organizerId);
        application.setStatus(status);
        return application;
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_locksVerifiesWritesSnapshotsAndAudits() {
        MeetingArrangement arrangement = arrangement(null, null, "APPLICATION", 30L, null, null, "安排一号会议室");
        MeetingArrangementRoom room = roomRow(null, null, 5L, 9L);
        when(arrangementMapper.insert(any(MeetingArrangement.class))).thenAnswer(invocation -> {
            MeetingArrangement entity = invocation.getArgument(0);
            entity.setId(70L);
            return 1;
        });

        Long id = txService.create(arrangement, List.of(room), operator, "key", "fp");

        assertEquals(70L, id);
        assertEquals(2L, arrangement.getArrangedBy());
        assertNotNull(arrangement.getArrangedAt());
        assertEquals("PENDING", arrangement.getConfirmStatus());
        assertNotNull(arrangement.getCreatedAt());
        verify(availabilityChecker).lockRoomsForUpdate(eq(1L), eq(Set.of(5L)));
        verify(availabilityChecker).loadAndVerifyRoom(1L, 5L, 9L, null, start, end, "安排会议室");
        verify(availabilityChecker).checkConflictsAndBuildSnapshot(eq(1L), eq(5L), eq(start), eq(end),
                isNull(), isNull(), any(LocalDateTime.class));
        assertEquals(10, room.getCapacitySnapshot());
        assertEquals(7L, room.getLocationSnapshot());
        assertEquals("AVAILABLE", room.getRoomStatusSnapshot());
        assertNull(room.getId());
        assertEquals(70L, room.getArrangementId());
        assertEquals("ARRANGED", room.getStatus());
        assertNotNull(room.getCreatedAt());
        verify(auditTrail).logStatus(1L, BIZ, 70L, "BUSINESS", null, "PENDING", "CREATE", operator,
                "安排一号会议室");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 70L, 1L, 2L);
    }

    @Test
    void create_rejectsEmptyRoomsAndTranslatesUniqueConflicts() {
        MeetingArrangement arrangement = arrangement(null, null, "APPLICATION", 30L, null, null, "安排");
        assertTrue(assertThrows(ServiceException.class,
                () -> txService.create(arrangement, List.of(), operator, "key", "fp"))
                .getMessage().contains("安排会议室明细不能为空"));

        when(arrangementMapper.insert(any(MeetingArrangement.class))).thenThrow(new DuplicateKeyException("dup"));
        MeetingArrangementRoom room = roomRow(null, null, 5L, null);
        assertTrue(assertThrows(ServiceException.class,
                () -> txService.create(arrangement, List.of(room), operator, "key", "fp"))
                .getMessage().contains("会议安排编号已存在"));
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());

        when(arrangementMapper.insert(any(MeetingArrangement.class))).thenAnswer(invocation -> {
            MeetingArrangement entity = invocation.getArgument(0);
            entity.setId(71L);
            return 1;
        });
        when(arrangementRoomMapper.insert(any(MeetingArrangementRoom.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        MeetingArrangementRoom room2 = roomRow(null, null, 5L, null);
        assertTrue(assertThrows(ServiceException.class,
                () -> txService.create(arrangement, List.of(room2), operator, "key", "fp"))
                .getMessage().contains("同一会议室内存在重复时段的安排明细"));
    }

    // ------------------------------------------------------------ 编辑

    @Test
    void update_locksOldAndNewRoomsAndReplacesRows() {
        MeetingArrangement current = arrangement(70L, "PENDING", "BOOKING", null, 40L, 1L, "原安排");
        MeetingArrangement patch = arrangement(70L, "PENDING", "BOOKING", null, 40L, null, "改到二号会议室");
        MeetingArrangementRoom existing = roomRow(75L, 70L, 6L, null);
        MeetingArrangementRoom fresh = roomRow(76L, 1L, 5L, 9L);

        txService.update(current, patch, List.of(existing), List.of(fresh), operator, "key", "fp");

        verify(availabilityChecker).lockRoomsForUpdate(eq(1L), eq(Set.of(5L, 6L)));
        verify(availabilityChecker).loadAndVerifyRoom(1L, 5L, 9L, null, start, end, "安排会议室");
        verify(availabilityChecker).checkConflictsAndBuildSnapshot(eq(1L), eq(5L), eq(start), eq(end),
                eq(40L), eq(70L), any(LocalDateTime.class));
        verify(arrangementMapper).update(isNull(), any());
        verify(arrangementRoomMapper).delete(any());
        verify(arrangementRoomMapper).insert(fresh);
        assertNull(fresh.getId());
        assertEquals(70L, fresh.getArrangementId());
        assertEquals("ARRANGED", fresh.getStatus());
        assertEquals(10, fresh.getCapacitySnapshot());
        verify(auditTrail).logStatus(1L, BIZ, 70L, "BUSINESS", "PENDING", "PENDING", "UPDATE", operator,
                "编辑会议安排");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 70L, 1L, 2L);
    }

    @Test
    void update_rejectsEmptyRoomsAndCasFailure() {
        MeetingArrangement current = arrangement(70L, "PENDING", "BOOKING", null, 40L, 1L, "原安排");
        MeetingArrangement patch = arrangement(70L, "PENDING", "BOOKING", null, 40L, null, "改");
        assertTrue(assertThrows(ServiceException.class,
                () -> txService.update(current, patch, List.of(), null, operator, "key", "fp"))
                .getMessage().contains("安排会议室明细不能为空"));

        when(arrangementMapper.update(isNull(), any())).thenReturn(0);
        MeetingArrangementRoom fresh = roomRow(76L, 1L, 5L, 9L);
        assertTrue(assertThrows(ServiceException.class,
                () -> txService.update(current, patch, List.of(), List.of(fresh), operator, "key", "fp"))
                .getMessage().contains("会议安排已被他人修改或删除"));
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    // ------------------------------------------------------------ 确认

    @Test
    void confirm_withBookingSourceWritesBackBookingAndHistory() {
        MeetingArrangement current = arrangement(70L, "PENDING", "BOOKING", null, 40L, 1L, "安排");
        MeetingArrangementRoom room = roomRow(75L, 70L, 5L, 9L);
        MeetingBooking sourceBooking = booking(40L, "SUBMITTED", 3L);

        txService.confirm(current, List.of(room), sourceBooking, null, "确认安排", "确认安排",
                60L, operator, "key", "fp");

        verify(availabilityChecker).lockRoomsForUpdate(eq(1L), eq(Set.of(5L)));
        verify(availabilityChecker).loadAndVerifyRoom(1L, 5L, 9L, null, start, end, "安排会议室");
        verify(availabilityChecker).checkConflictsAndBuildSnapshot(eq(1L), eq(5L), eq(start), eq(end),
                eq(40L), eq(70L), any(LocalDateTime.class));
        assertEquals(10, room.getCapacitySnapshot());
        verify(arrangementRoomMapper).update(isNull(), any());
        verify(arrangementMapper).update(isNull(), any());
        verify(bookingMapper).update(isNull(), any());
        verify(bookingRoomMapper).update(isNull(), any());
        verify(applicationMapper, never()).update(isNull(), any());
        verify(auditTrail).logStatus(1L, MeetingBookingConstants.BIZ_BOOKING, 40L, "BUSINESS",
                "SUBMITTED", "CONFIRMED", "CONFIRM", operator, "会议安排确认回写：确认安排");
        verify(historyRecorder).append(eq(1L), eq("ARRANGEMENT"), eq(70L), eq("APPROVED"), eq(operator),
                eq("确认安排"), eq(60L), any(LocalDateTime.class));
        verify(auditTrail).logStatus(1L, BIZ, 70L, "BUSINESS", "PENDING", "CONFIRMED", "CONFIRM", operator,
                "确认安排");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 70L, 1L, 2L);
    }

    @Test
    void confirm_withApplicationSourceWritesBackApplication() {
        MeetingArrangement current = arrangement(70L, "PENDING", "APPLICATION", 30L, null, 1L, "安排");
        MeetingArrangementRoom room = roomRow(75L, 70L, 5L, 9L);
        MeetingApplication sourceApplication = application(30L, "APPROVED", 3L);

        txService.confirm(current, List.of(room), null, sourceApplication, "确认安排", "确认安排",
                null, operator, "key", "fp");

        verify(availabilityChecker).checkConflictsAndBuildSnapshot(eq(1L), eq(5L), eq(start), eq(end),
                isNull(), eq(70L), any(LocalDateTime.class));
        verify(applicationMapper).update(isNull(), any());
        verify(bookingMapper, never()).update(isNull(), any());
        verify(bookingRoomMapper, never()).update(isNull(), any());
        verify(auditTrail).logStatus(1L, MeetingBookingConstants.BIZ_APPLICATION, 30L, "BUSINESS",
                "APPROVED", "ARRANGED", "ARRANGE", operator, "会议申请已安排：确认安排");
        verify(historyRecorder).append(eq(1L), eq("ARRANGEMENT"), eq(70L), eq("APPROVED"), eq(operator),
                eq("确认安排"), isNull(), any(LocalDateTime.class));
        verify(idempotencyGuard).record(BIZ, "key", "fp", 70L, 1L, 2L);
    }

    @Test
    void confirm_skipsWriteBackWhenSourceAlreadyFinal() {
        MeetingArrangement current = arrangement(70L, "PENDING", "ADJUSTMENT", 30L, 40L, 1L, "调整");
        MeetingArrangementRoom room = roomRow(75L, 70L, 5L, 9L);
        MeetingBooking confirmedBooking = booking(40L, "CONFIRMED", 3L);
        MeetingApplication arrangedApp = application(30L, "ARRANGED", 3L);

        txService.confirm(current, List.of(room), confirmedBooking, arrangedApp, "确认", "确认",
                null, operator, "key", "fp");

        verify(bookingMapper, never()).update(isNull(), any());
        verify(bookingRoomMapper, never()).update(isNull(), any());
        verify(applicationMapper, never()).update(isNull(), any());
        verify(historyRecorder).append(eq(1L), eq("ARRANGEMENT"), eq(70L), eq("APPROVED"), eq(operator),
                eq("确认"), isNull(), any(LocalDateTime.class));
        verify(auditTrail).logStatus(1L, BIZ, 70L, "BUSINESS", "PENDING", "CONFIRMED", "CONFIRM", operator,
                "确认");
    }

    @Test
    void confirm_sourceWrongStatusRaisesConflictAndRollsBackSideEffects() {
        MeetingArrangement current = arrangement(70L, "PENDING", "BOOKING", null, 40L, 1L, "安排");
        MeetingArrangementRoom room = roomRow(75L, 70L, 5L, 9L);
        MeetingBooking draftBooking = booking(40L, "DRAFT", 3L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.confirm(current, List.of(room), draftBooking, null, "确认", "确认",
                        null, operator, "key", "fp"));
        assertTrue(ex.getMessage().contains("来源会议预约当前状态不允许安排确认：DRAFT"));
        assertEquals(409, ex.getCode().intValue());
        verify(historyRecorder, never()).append(any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
        verify(auditTrail, never()).logStatus(eq(1L), eq(BIZ), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void confirm_applicationWrongStatusAndMissingSourceRaise() {
        MeetingArrangement current = arrangement(70L, "PENDING", "APPLICATION", 30L, null, 1L, "安排");
        MeetingArrangementRoom room = roomRow(75L, 70L, 5L, 9L);
        MeetingApplication submittedApp = application(30L, "SUBMITTED", 3L);
        ServiceException wrongStatus = assertThrows(ServiceException.class,
                () -> txService.confirm(current, List.of(room), null, submittedApp, "确认", "确认",
                        null, operator, "key", "fp"));
        assertTrue(wrongStatus.getMessage().contains("来源会议申请当前状态不允许安排确认：SUBMITTED"));
        assertEquals(409, wrongStatus.getCode().intValue());

        ServiceException missing = assertThrows(ServiceException.class,
                () -> txService.confirm(current, List.of(room), null, null, "确认", "确认",
                        null, operator, "key", "fp"));
        assertTrue(missing.getMessage().contains("来源会议申请不存在或无权访问"));
    }

    @Test
    void confirm_casZeroRowsThrowsBeforeWriteBack() {
        when(arrangementMapper.update(isNull(), any())).thenReturn(0);
        MeetingArrangement current = arrangement(70L, "PENDING", "BOOKING", null, 40L, 1L, "安排");
        MeetingArrangementRoom room = roomRow(75L, 70L, 5L, 9L);
        MeetingBooking booking = booking(40L, "SUBMITTED", 3L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.confirm(current, List.of(room), booking, null, "确认", "确认",
                        null, operator, "key", "fp"));
        assertTrue(ex.getMessage().contains("会议安排已被他人修改或删除"));
        verify(bookingMapper, never()).update(isNull(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void confirm_bookingWriteBackCasZeroRowsThrows() {
        when(bookingMapper.update(isNull(), any())).thenReturn(0);
        MeetingArrangement current = arrangement(70L, "PENDING", "BOOKING", null, 40L, 1L, "安排");
        MeetingArrangementRoom room = roomRow(75L, 70L, 5L, 9L);
        MeetingBooking booking = booking(40L, "SUBMITTED", 3L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.confirm(current, List.of(room), booking, null, "确认", "确认",
                        null, operator, "key", "fp"));
        assertTrue(ex.getMessage().contains("来源会议预约已被他人修改或删除"));
        verify(historyRecorder, never()).append(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void confirm_rejectsEmptyRooms() {
        MeetingArrangement current = arrangement(70L, "PENDING", "BOOKING", null, 40L, 1L, "安排");
        assertTrue(assertThrows(ServiceException.class,
                () -> txService.confirm(current, List.of(), booking(40L, "SUBMITTED", 3L), null,
                        "确认", "确认", null, operator, "key", "fp"))
                .getMessage().contains("安排会议室明细不能为空"));
    }

    // ------------------------------------------------------------ 驳回

    @Test
    void reject_cancelsRoomsAppendsHistoryAndDoesNotWriteBack() {
        MeetingArrangement current = arrangement(70L, "PENDING", "BOOKING", null, 40L, 1L, "安排");
        MeetingArrangementRoom room = roomRow(75L, 70L, 5L, 9L);

        txService.reject(current, List.of(room), "时间冲突", "已改期", 61L, operator, "key", "fp");

        verify(availabilityChecker).lockRoomsForUpdate(eq(1L), eq(Set.of(5L)));
        verify(availabilityChecker, never()).loadAndVerifyRoom(any(), any(), any(), any(), any(), any(), anyString());
        verify(arrangementRoomMapper).update(isNull(), any());
        verify(arrangementMapper).update(isNull(), any());
        verify(bookingMapper, never()).update(isNull(), any());
        verify(applicationMapper, never()).update(isNull(), any());
        verify(historyRecorder).append(eq(1L), eq("ARRANGEMENT"), eq(70L), eq("REJECTED"), eq(operator),
                eq("已改期"), eq(61L), any(LocalDateTime.class));
        verify(auditTrail).logStatus(1L, BIZ, 70L, "BUSINESS", "PENDING", "REJECTED", "REJECT", operator,
                "时间冲突");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 70L, 1L, 2L);

        when(arrangementMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.reject(current, List.of(room), "时间冲突", "已改期", null, operator, "key", "fp"));
        assertTrue(ex.getMessage().contains("会议安排已被他人修改或删除"));
    }
}
