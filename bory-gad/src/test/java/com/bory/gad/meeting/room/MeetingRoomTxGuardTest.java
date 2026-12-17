package com.bory.gad.meeting.room;

import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.room.constants.MeetingRoomConstants;
import com.bory.gad.meeting.room.domain.MeetingRoom;
import com.bory.gad.meeting.room.domain.MeetingRoomStatusHistory;
import com.bory.gad.meeting.room.domain.MeetingRoomVersion;
import com.bory.gad.meeting.room.mapper.MeetingRoomMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomStatusHistoryMapper;
import com.bory.gad.meeting.room.mapper.MeetingRoomVersionMapper;
import com.bory.gad.meeting.room.service.impl.MeetingRoomTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 会议室档案写事务守卫：主档/版本/状态历史/状态审计/幂等键同事务落库，
 * 唯一键冲突翻译、审计原因截断与 CAS 失败（0 行）回滚拦截。
 */
class MeetingRoomTxGuardTest extends MeetingRoomGuardTestBase {

    private static final String BIZ = MeetingRoomConstants.BIZ_ROOM;

    private MeetingRoomMapper roomMapper;

    private MeetingRoomVersionMapper versionMapper;

    private MeetingRoomStatusHistoryMapper statusHistoryMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private MeetingRoomTxService txService;

    @BeforeEach
    void setUp() {
        roomMapper = mock(MeetingRoomMapper.class);
        versionMapper = mock(MeetingRoomVersionMapper.class);
        statusHistoryMapper = mock(MeetingRoomStatusHistoryMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new MeetingRoomTxService(roomMapper, versionMapper, statusHistoryMapper,
                auditTrail, idempotencyGuard);
    }

    private MeetingRoom room(long id, long companyId, String roomStatus, String openStatus, int versionNo) {
        MeetingRoom room = new MeetingRoom();
        room.setId(id);
        room.setCompanyId(companyId);
        room.setRoomCode("GAD-MR-000001");
        room.setRoomName("一号会议室");
        room.setRoomType("STANDARD");
        room.setOpenStatus(openStatus);
        room.setRoomStatus(roomStatus);
        room.setVersionNo(versionNo);
        return room;
    }

    private MeetingRoomVersion version(int versionNo, String reason) {
        MeetingRoomVersion version = new MeetingRoomVersion();
        version.setVersionNo(versionNo);
        version.setBeforeSnapshot("{\"versionNo\":1}");
        version.setAfterSnapshot("{\"versionNo\":2}");
        version.setChangeReason(reason);
        return version;
    }

    private MeetingRoomStatusHistory history(String before, String after, String sourceType) {
        MeetingRoomStatusHistory history = new MeetingRoomStatusHistory();
        history.setBeforeStatus(before);
        history.setAfterStatus(after);
        history.setReason("状态调整");
        history.setSourceType(sourceType);
        return history;
    }

    @Test
    void create_persistsVersionHistoryAuditAndRecords() {
        MeetingRoom room = room(42L, 1L, MeetingRoomConstants.ROOM_STATUS_AVAILABLE,
                MeetingRoomConstants.OPEN_STATUS_OPEN, 1);
        MeetingRoomVersion version = version(1, MeetingRoomConstants.DEFAULT_CREATE_REASON);
        MeetingRoomStatusHistory initial = history(null, MeetingRoomConstants.ROOM_STATUS_AVAILABLE,
                MeetingRoomConstants.SOURCE_CREATE);

        Long result = txService.create(room, version, initial, operator, "k", "fp");

        assertEquals(42L, result);
        verify(roomMapper).insert(room);
        assertNotNull(room.getCreatedAt());
        assertNotNull(room.getUpdatedAt());

        verify(versionMapper).insert(version);
        assertEquals(42L, version.getRoomId());
        assertEquals(1L, version.getCompanyId());
        assertEquals(2L, version.getOperatorId());
        assertNotNull(version.getOperatedAt());
        assertNotNull(version.getCreatedAt());

        verify(statusHistoryMapper).insert(initial);
        assertEquals(42L, initial.getRoomId());
        assertEquals(1L, initial.getCompanyId());
        assertEquals(2L, initial.getOperatorId());
        assertNotNull(initial.getOperatedAt());
        assertNotNull(initial.getCreatedAt());

        verify(auditTrail).logStatus(1L, BIZ, 42L, "BUSINESS", null,
                MeetingRoomConstants.ROOM_STATUS_AVAILABLE, MeetingRoomConstants.ACTION_CREATE,
                operator, MeetingRoomConstants.DEFAULT_CREATE_REASON);
        verify(idempotencyGuard).record(BIZ, "k", "fp", 42L, 1L, 2L);
    }

    @Test
    void create_truncatesLongReasonForAudit() {
        MeetingRoom room = room(43L, 1L, MeetingRoomConstants.ROOM_STATUS_AVAILABLE,
                MeetingRoomConstants.OPEN_STATUS_OPEN, 1);
        String longReason = "x".repeat(800);
        MeetingRoomVersion version = version(1, longReason);
        MeetingRoomStatusHistory initial = history(null, MeetingRoomConstants.ROOM_STATUS_AVAILABLE,
                MeetingRoomConstants.SOURCE_CREATE);

        txService.create(room, version, initial, operator, "k", "fp");

        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(43L), eq("BUSINESS"), isNull(),
                eq(MeetingRoomConstants.ROOM_STATUS_AVAILABLE), eq(MeetingRoomConstants.ACTION_CREATE),
                eq(operator), reasonCaptor.capture());
        assertEquals(MeetingRoomConstants.STATUS_LOG_REASON_MAX_LEN, reasonCaptor.getValue().length());
    }

    @Test
    void create_translatesDuplicateKeyException() {
        MeetingRoom room = room(44L, 1L, MeetingRoomConstants.ROOM_STATUS_AVAILABLE,
                MeetingRoomConstants.OPEN_STATUS_OPEN, 1);
        when(roomMapper.insert(any(MeetingRoom.class))).thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(room, version(1, "创建会议室"),
                        history(null, MeetingRoomConstants.ROOM_STATUS_AVAILABLE, MeetingRoomConstants.SOURCE_CREATE),
                        operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("会议室编码已存在"));
        verify(versionMapper, never()).insert(any(MeetingRoomVersion.class));
        verify(statusHistoryMapper, never()).insert(any(MeetingRoomStatusHistory.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_persistsVersionAuditAndRecords() {
        MeetingRoom current = room(10L, 1L, MeetingRoomConstants.ROOM_STATUS_AVAILABLE,
                MeetingRoomConstants.OPEN_STATUS_OPEN, 2);
        MeetingRoom patch = room(10L, 1L, MeetingRoomConstants.ROOM_STATUS_AVAILABLE,
                MeetingRoomConstants.OPEN_STATUS_OPEN, 3);
        MeetingRoomVersion version = version(3, "改名");
        when(roomMapper.update(isNull(), any())).thenReturn(1);

        txService.update(current, patch, version, operator, "k", "fp");

        verify(roomMapper).update(isNull(), any());
        verify(versionMapper).insert(version);
        assertEquals(10L, version.getRoomId());
        assertEquals(1L, version.getCompanyId());
        assertEquals(3, version.getVersionNo());
        assertEquals(2L, version.getOperatorId());
        verify(auditTrail).logStatus(1L, BIZ, 10L, "BUSINESS", MeetingRoomConstants.ROOM_STATUS_AVAILABLE,
                MeetingRoomConstants.ROOM_STATUS_AVAILABLE, MeetingRoomConstants.ACTION_UPDATE,
                operator, "改名");
        verify(idempotencyGuard).record(BIZ, "k", "fp", 10L, 1L, 2L);
    }

    @Test
    void update_rejectsZeroRowsWithConflict() {
        MeetingRoom current = room(10L, 1L, MeetingRoomConstants.ROOM_STATUS_AVAILABLE,
                MeetingRoomConstants.OPEN_STATUS_OPEN, 2);
        MeetingRoom patch = room(10L, 1L, MeetingRoomConstants.ROOM_STATUS_AVAILABLE,
                MeetingRoomConstants.OPEN_STATUS_OPEN, 3);
        when(roomMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.update(current, patch, version(3, "改名"), operator, "k", "fp"));

        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        assertTrue(ex.getMessage().contains("会议室档案已被他人修改或删除"));
        verify(versionMapper, never()).insert(any(MeetingRoomVersion.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void transition_persistsVersionHistoriesAuditAndRecords() {
        MeetingRoom current = room(10L, 1L, MeetingRoomConstants.ROOM_STATUS_AVAILABLE,
                MeetingRoomConstants.OPEN_STATUS_OPEN, 1);
        MeetingRoom patch = room(10L, 1L, MeetingRoomConstants.ROOM_STATUS_MAINTENANCE,
                MeetingRoomConstants.OPEN_STATUS_CLOSED, 2);
        MeetingRoomVersion version = version(2, "检修并关闭");
        MeetingRoomStatusHistory roomHistory = history(MeetingRoomConstants.ROOM_STATUS_AVAILABLE,
                MeetingRoomConstants.ROOM_STATUS_MAINTENANCE, MeetingRoomConstants.SOURCE_ROOM_STATUS);
        LocalDateTime explicitTime = LocalDateTime.of(2026, 5, 1, 8, 0, 0);
        roomHistory.setOperatedAt(explicitTime);
        MeetingRoomStatusHistory openHistory = history(MeetingRoomConstants.OPEN_STATUS_OPEN,
                MeetingRoomConstants.OPEN_STATUS_CLOSED, MeetingRoomConstants.SOURCE_OPEN_STATUS);
        when(roomMapper.update(isNull(), any())).thenReturn(1);

        txService.transition(current, patch, version, List.of(roomHistory, openHistory),
                operator, "k", "fp");

        verify(roomMapper).update(isNull(), any());
        verify(versionMapper).insert(version);
        assertEquals(10L, version.getRoomId());
        assertEquals(1L, version.getCompanyId());
        assertEquals(2, version.getVersionNo());

        ArgumentCaptor<MeetingRoomStatusHistory> historyCaptor =
                ArgumentCaptor.forClass(MeetingRoomStatusHistory.class);
        verify(statusHistoryMapper, org.mockito.Mockito.times(2)).insert(historyCaptor.capture());
        List<MeetingRoomStatusHistory> saved = historyCaptor.getAllValues();
        assertEquals(2, saved.size());
        assertEquals(10L, saved.get(0).getRoomId());
        assertEquals(1L, saved.get(0).getCompanyId());
        assertEquals(2L, saved.get(0).getOperatorId());
        assertEquals(explicitTime, saved.get(0).getOperatedAt());
        assertNotNull(saved.get(0).getCreatedAt());
        assertEquals(MeetingRoomConstants.OPEN_STATUS_OPEN, saved.get(1).getBeforeStatus());
        assertEquals(MeetingRoomConstants.OPEN_STATUS_CLOSED, saved.get(1).getAfterStatus());
        assertNotNull(saved.get(1).getOperatedAt());
        assertNotNull(saved.get(1).getCreatedAt());

        verify(auditTrail).logStatus(1L, BIZ, 10L, "BUSINESS", MeetingRoomConstants.ROOM_STATUS_AVAILABLE,
                MeetingRoomConstants.ROOM_STATUS_MAINTENANCE, MeetingRoomConstants.ACTION_STATUS,
                operator, "检修并关闭");
        verify(idempotencyGuard).record(BIZ, "k", "fp", 10L, 1L, 2L);
    }

    @Test
    void transition_rejectsZeroRowsWithConflict() {
        MeetingRoom current = room(10L, 1L, MeetingRoomConstants.ROOM_STATUS_AVAILABLE,
                MeetingRoomConstants.OPEN_STATUS_OPEN, 1);
        MeetingRoom patch = room(10L, 1L, MeetingRoomConstants.ROOM_STATUS_MAINTENANCE,
                MeetingRoomConstants.OPEN_STATUS_OPEN, 2);
        when(roomMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.transition(current, patch, version(2, "检修"),
                        List.of(history(MeetingRoomConstants.ROOM_STATUS_AVAILABLE,
                                MeetingRoomConstants.ROOM_STATUS_MAINTENANCE, MeetingRoomConstants.SOURCE_ROOM_STATUS)),
                        operator, "k", "fp"));

        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        assertTrue(ex.getMessage().contains("会议室档案已被他人修改或删除"));
        verify(versionMapper, never()).insert(any(MeetingRoomVersion.class));
        verify(statusHistoryMapper, never()).insert(any(MeetingRoomStatusHistory.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }
}
