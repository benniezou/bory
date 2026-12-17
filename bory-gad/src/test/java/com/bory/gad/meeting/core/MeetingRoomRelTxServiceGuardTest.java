package com.bory.gad.meeting.core;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.booking.service.impl.MeetingRoomAvailabilityChecker;
import com.bory.gad.meeting.core.constants.MeetingCoreConstants;
import com.bory.gad.meeting.core.domain.MeetingInfo;
import com.bory.gad.meeting.core.domain.MeetingRoomRel;
import com.bory.gad.meeting.core.mapper.MeetingInfoMapper;
import com.bory.gad.meeting.core.mapper.MeetingRoomRelMapper;
import com.bory.gad.meeting.core.service.impl.MeetingRoomRelTxService;
import com.bory.gad.meeting.room.domain.MeetingRoom;
import com.bory.gad.meeting.room.domain.MeetingRoomLayout;
import com.bory.gad.meeting.room.mapper.MeetingRoomLayoutMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 会议会议室关联写事务守卫：复用 5B 会议室行锁（按 room_id 升序 FOR UPDATE）串行化并发、
 * 5A 会议室可占用性（同公司/开放/可用/布局归属与启用）、快照回填（名称/位置/容量）、
 * 唯一键（会议+会议室+开始时间）与三类占用冲突（本表/预约/安排，分别排除自身 rel.id、
 * 来源 booking_id、来源 arrangement_id）、DuplicateKey 翻译、更新/移除 CAS 0 行 → 409。
 */
class MeetingRoomRelTxServiceGuardTest extends MeetingCoreGuardTestBase {

    private static final String BIZ = MeetingCoreConstants.BIZ_ROOM_REL;

    private MeetingRoomRelMapper roomRelMapper;

    private MeetingInfoMapper meetingInfoMapper;

    private MeetingRoomMapper roomMapper;

    private MeetingRoomLayoutMapper layoutMapper;

    private MeetingRoomAvailabilityChecker availabilityChecker;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private MeetingRoomRelTxService txService;

    private final LocalDateTime start = LocalDateTime.of(2026, 12, 20, 9, 0);

    private final LocalDateTime end = LocalDateTime.of(2026, 12, 20, 11, 0);

    @BeforeEach
    void setUp() {
        roomRelMapper = mock(MeetingRoomRelMapper.class);
        meetingInfoMapper = mock(MeetingInfoMapper.class);
        roomMapper = mock(MeetingRoomMapper.class);
        layoutMapper = mock(MeetingRoomLayoutMapper.class);
        availabilityChecker = mock(MeetingRoomAvailabilityChecker.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new MeetingRoomRelTxService(roomRelMapper, meetingInfoMapper, roomMapper, layoutMapper,
                availabilityChecker, auditTrail, idempotencyGuard);
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L, "PLANNED", 40L, 50L));
        when(roomMapper.selectById(5L)).thenReturn(room(5L, 1L, "OPEN", "AVAILABLE", "一号会议室", 7L, 10));
        when(roomMapper.selectById(6L)).thenReturn(room(6L, 1L, "OPEN", "AVAILABLE", "二号会议室", 8L, 20));
        when(layoutMapper.selectById(9L)).thenReturn(layout(9L, 5L, "ACTIVE", "U型布局"));
        when(availabilityChecker.lockRoomsForUpdate(any(), any())).thenReturn(List.of(5L));
        when(roomRelMapper.selectCount(any())).thenReturn(0L);
        when(roomRelMapper.insert(any(MeetingRoomRel.class))).thenAnswer(invocation -> {
            MeetingRoomRel inserted = invocation.getArgument(0);
            inserted.setId(80L);
            return 1;
        });
        when(roomRelMapper.update(isNull(), any())).thenReturn(1);
        when(roomRelMapper.delete(any())).thenReturn(1);
        when(roomRelMapper.selectActiveConflictMeetingRoomRelIds(any(), any(), any(), any(), any()))
                .thenReturn(List.of());
        when(roomRelMapper.selectActiveConflictBookingRoomIds(any(), any(), any(), any(), any()))
                .thenReturn(List.of());
        when(roomRelMapper.selectActiveConflictArrangementRoomIds(any(), any(), any(), any(), any()))
                .thenReturn(List.of());
    }

    private MeetingInfo meeting(long companyId, String status, Long bookingId, Long arrangementId) {
        MeetingInfo meeting = new MeetingInfo();
        meeting.setId(10L);
        meeting.setCompanyId(companyId);
        meeting.setMeetingNo("GAD-MT000001");
        meeting.setStatus(status);
        meeting.setBookingId(bookingId);
        meeting.setArrangementId(arrangementId);
        return meeting;
    }

    private MeetingInfo validatedMeeting() {
        MeetingInfo meeting = new MeetingInfo();
        meeting.setId(10L);
        meeting.setCompanyId(1L);
        return meeting;
    }

    private MeetingRoom room(long id, long companyId, String openStatus, String roomStatus,
                             String name, Long locationId, Integer capacity) {
        MeetingRoom room = new MeetingRoom();
        room.setId(id);
        room.setCompanyId(companyId);
        room.setRoomName(name);
        room.setLocationId(locationId);
        room.setCapacity(capacity);
        room.setOpenStatus(openStatus);
        room.setRoomStatus(roomStatus);
        return room;
    }

    private MeetingRoomLayout layout(long id, long roomId, String status, String name) {
        MeetingRoomLayout layout = new MeetingRoomLayout();
        layout.setId(id);
        layout.setRoomId(roomId);
        layout.setStatus(status);
        layout.setLayoutName(name);
        return layout;
    }

    private MeetingRoomRel rel(long roomId, Long layoutId) {
        MeetingRoomRel rel = new MeetingRoomRel();
        rel.setMeetingId(10L);
        rel.setRoomId(roomId);
        rel.setLayoutId(layoutId);
        rel.setUsageType("MAIN");
        rel.setStartAt(start);
        rel.setEndAt(end);
        return rel;
    }

    private MeetingRoomRel existingRel() {
        MeetingRoomRel rel = rel(5L, 9L);
        rel.setId(80L);
        rel.setRoomNameSnapshot("一号会议室");
        rel.setLocationSnapshot(7L);
        rel.setCapacitySnapshot(10);
        return rel;
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_locksRoomFillsSnapshotAuditsAndRecordsIdempotency() {
        MeetingRoomRel rel = rel(5L, 9L);

        Long id = txService.create(validatedMeeting(), rel, operator, "key", "fp");

        assertEquals(80L, id);
        verify(availabilityChecker).lockRoomsForUpdate(1L, List.of(5L));
        ArgumentCaptor<MeetingRoomRel> captor = ArgumentCaptor.forClass(MeetingRoomRel.class);
        verify(roomRelMapper).insert(captor.capture());
        MeetingRoomRel saved = captor.getValue();
        assertEquals("一号会议室", saved.getRoomNameSnapshot());
        assertEquals(7L, saved.getLocationSnapshot());
        assertEquals(10, saved.getCapacitySnapshot());
        assertNotNull(saved.getCreatedAt());
        verify(auditTrail).logStatus(1L, BIZ, 80L, StatusLog.DIM_BUSINESS, null,
                MeetingCoreConstants.AUDIT_VIRTUAL_ACTIVE, MeetingCoreConstants.ACTION_CREATE,
                operator, "新增会议会议室关联：一号会议室");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 80L, 1L, 2L);
    }

    @Test
    void create_rejectsLockedMeetingStatusBeforeLockingRoom() {
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L, "CANCELLED", null, null));
        ServiceException cancelled = assertThrows(ServiceException.class,
                () -> txService.create(validatedMeeting(), rel(5L, null), operator, "key", "fp"));
        assertEquals("正式会议当前状态不允许维护会议室关联：CANCELLED", cancelled.getMessage());

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L, "COMPLETED", null, null));
        ServiceException completed = assertThrows(ServiceException.class,
                () -> txService.create(validatedMeeting(), rel(5L, null), operator, "key", "fp"));
        assertEquals("正式会议当前状态不允许维护会议室关联：COMPLETED", completed.getMessage());

        verify(availabilityChecker, never()).lockRoomsForUpdate(any(), any());
        verify(roomRelMapper, never()).insert(any(MeetingRoomRel.class));
    }

    @Test
    void create_rejectsCrossCompanyOrMissingMeeting() {
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(2L, "PLANNED", null, null));
        assertEquals("正式会议不存在或无权访问", assertThrows(ServiceException.class,
                () -> txService.create(validatedMeeting(), rel(5L, null), operator, "key", "fp")).getMessage());

        when(meetingInfoMapper.selectById(10L)).thenReturn(null);
        assertEquals("正式会议不存在或无权访问", assertThrows(ServiceException.class,
                () -> txService.create(validatedMeeting(), rel(5L, null), operator, "key", "fp")).getMessage());
    }

    @Test
    void create_rejectsUnavailableRoomOrCrossCompanyRoom() {
        when(roomMapper.selectById(5L)).thenReturn(null);
        assertEquals("会议室不存在或无权访问", assertThrows(ServiceException.class,
                () -> txService.create(validatedMeeting(), rel(5L, null), operator, "key", "fp")).getMessage());

        when(roomMapper.selectById(5L)).thenReturn(room(5L, 2L, "OPEN", "AVAILABLE", "一号会议室", 7L, 10));
        assertEquals("会议室不存在或无权访问", assertThrows(ServiceException.class,
                () -> txService.create(validatedMeeting(), rel(5L, null), operator, "key", "fp")).getMessage());

        when(roomMapper.selectById(5L)).thenReturn(room(5L, 1L, "CLOSED", "AVAILABLE", "一号会议室", 7L, 10));
        assertEquals("会议室未开放：一号会议室", assertThrows(ServiceException.class,
                () -> txService.create(validatedMeeting(), rel(5L, null), operator, "key", "fp")).getMessage());

        when(roomMapper.selectById(5L)).thenReturn(room(5L, 1L, "OPEN", "MAINTENANCE", "一号会议室", 7L, 10));
        assertEquals("会议室当前状态不可用：一号会议室（MAINTENANCE）", assertThrows(ServiceException.class,
                () -> txService.create(validatedMeeting(), rel(5L, null), operator, "key", "fp")).getMessage());
    }

    @Test
    void create_validatesLayoutOwnershipAndActiveStatus() {
        when(layoutMapper.selectById(9L)).thenReturn(null);
        assertEquals("会议室布局不存在或不属于该会议室", assertThrows(ServiceException.class,
                () -> txService.create(validatedMeeting(), rel(5L, 9L), operator, "key", "fp")).getMessage());

        when(layoutMapper.selectById(9L)).thenReturn(layout(9L, 6L, "ACTIVE", "U型布局"));
        assertEquals("会议室布局不存在或不属于该会议室", assertThrows(ServiceException.class,
                () -> txService.create(validatedMeeting(), rel(5L, 9L), operator, "key", "fp")).getMessage());

        when(layoutMapper.selectById(9L)).thenReturn(layout(9L, 5L, "INACTIVE", "U型布局"));
        assertEquals("会议室布局已停用：U型布局", assertThrows(ServiceException.class,
                () -> txService.create(validatedMeeting(), rel(5L, 9L), operator, "key", "fp")).getMessage());
    }

    @Test
    void create_rejectsDuplicateUniqueKeyBeforeOverlapCheck() {
        when(roomRelMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(validatedMeeting(), rel(5L, null), operator, "key", "fp"));

        assertEquals("该会议已关联同一会议室同一开始时间的使用记录", ex.getMessage());
        verify(roomRelMapper, never()).selectActiveConflictMeetingRoomRelIds(any(), any(), any(), any(), any());
        verify(roomRelMapper, never()).insert(any(MeetingRoomRel.class));
    }

    @Test
    void create_rejectsOverlapWithRelBookingAndArrangementRespectively() {
        when(roomRelMapper.selectActiveConflictMeetingRoomRelIds(1L, 5L, start, end, null))
                .thenReturn(List.of(81L));
        assertEquals("会议室在所选时段已被占用，无法关联：roomId=5", assertThrows(ServiceException.class,
                () -> txService.create(validatedMeeting(), rel(5L, null), operator, "key", "fp")).getMessage());

        when(roomRelMapper.selectActiveConflictMeetingRoomRelIds(1L, 5L, start, end, null)).thenReturn(List.of());
        when(roomRelMapper.selectActiveConflictBookingRoomIds(1L, 5L, start, end, 40L)).thenReturn(List.of(41L));
        assertEquals("会议室在所选时段已被占用，无法关联：roomId=5", assertThrows(ServiceException.class,
                () -> txService.create(validatedMeeting(), rel(5L, null), operator, "key", "fp")).getMessage());

        when(roomRelMapper.selectActiveConflictBookingRoomIds(1L, 5L, start, end, 40L)).thenReturn(List.of());
        when(roomRelMapper.selectActiveConflictArrangementRoomIds(1L, 5L, start, end, 50L)).thenReturn(List.of(51L));
        assertEquals("会议室在所选时段已被占用，无法关联：roomId=5", assertThrows(ServiceException.class,
                () -> txService.create(validatedMeeting(), rel(5L, null), operator, "key", "fp")).getMessage());

        verify(roomRelMapper, times(3)).selectActiveConflictBookingRoomIds(1L, 5L, start, end, 40L);
        verify(roomRelMapper, times(3)).selectActiveConflictArrangementRoomIds(1L, 5L, start, end, 50L);
        verify(roomRelMapper, never()).insert(any(MeetingRoomRel.class));
    }

    @Test
    void create_translatesDuplicateKeyException() {
        when(roomRelMapper.insert(any(MeetingRoomRel.class))).thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(validatedMeeting(), rel(5L, null), operator, "key", "fp"));

        assertEquals("该会议已关联同一会议室同一开始时间的使用记录", ex.getMessage());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ 编辑 / 移除

    @Test
    @SuppressWarnings("unchecked")
    void update_locksOldAndNewRoomsExcludesSelfAndAudits() {
        MeetingRoomRel existing = existingRel();
        MeetingRoomRel patch = rel(6L, null);
        patch.setUsageType("BRANCH");

        txService.update(validatedMeeting(), existing, patch, operator, "key", "fp");

        ArgumentCaptor<Collection<Long>> roomsCaptor = ArgumentCaptor.forClass(Collection.class);
        verify(availabilityChecker).lockRoomsForUpdate(eq(1L), roomsCaptor.capture());
        Collection<Long> locked = roomsCaptor.getValue();
        assertEquals(2, locked.size());
        assertTrue(locked.contains(5L) && locked.contains(6L));
        verify(roomRelMapper).selectActiveConflictMeetingRoomRelIds(1L, 6L, start, end, 80L);
        verify(roomRelMapper).selectActiveConflictBookingRoomIds(1L, 6L, start, end, 40L);
        verify(roomRelMapper).selectActiveConflictArrangementRoomIds(1L, 6L, start, end, 50L);
        verify(roomRelMapper).update(isNull(), any());
        verify(auditTrail).logStatus(1L, BIZ, 80L, StatusLog.DIM_BUSINESS,
                MeetingCoreConstants.AUDIT_VIRTUAL_ACTIVE, MeetingCoreConstants.AUDIT_VIRTUAL_ACTIVE,
                MeetingCoreConstants.ACTION_UPDATE, operator, "编辑会议会议室关联：二号会议室");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 80L, 1L, 2L);
    }

    @Test
    void update_zeroRowsThrowsConflict() {
        when(roomRelMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class, () -> txService.update(
                validatedMeeting(), existingRel(), rel(5L, 9L), operator, "key", "fp"));

        assertEquals(409, ex.getCode().intValue());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void remove_locksRoomDeletesAndAuditsRemoval() {
        MeetingRoomRel existing = existingRel();

        txService.remove(validatedMeeting(), existing, operator, "key", "fp");

        verify(availabilityChecker).lockRoomsForUpdate(1L, List.of(5L));
        verify(roomRelMapper).delete(any());
        verify(auditTrail).logStatus(1L, BIZ, 80L, StatusLog.DIM_BUSINESS,
                MeetingCoreConstants.AUDIT_VIRTUAL_ACTIVE, MeetingCoreConstants.AUDIT_VIRTUAL_REMOVED,
                MeetingCoreConstants.ACTION_REMOVE, operator, "移除会议会议室关联");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 80L, 1L, 2L);

        when(roomRelMapper.delete(any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.remove(validatedMeeting(), existing, operator, "key2", "fp2"));
        assertEquals(409, ex.getCode().intValue());
    }
}
