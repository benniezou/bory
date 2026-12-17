package com.bory.gad.meeting.core;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.core.domain.MeetingInfo;
import com.bory.gad.meeting.core.domain.MeetingRoomRel;
import com.bory.gad.meeting.core.dto.MeetingRoomRelQuery;
import com.bory.gad.meeting.core.dto.MeetingRoomRelUpsertRequest;
import com.bory.gad.meeting.core.mapper.MeetingInfoMapper;
import com.bory.gad.meeting.core.mapper.MeetingRoomRelMapper;
import com.bory.gad.meeting.core.service.impl.MeetingRoomRelServiceImpl;
import com.bory.gad.meeting.core.service.impl.MeetingRoomRelTxService;
import com.bory.gad.meeting.core.vo.MeetingRoomRelVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 会议会议室关联编排守卫：默认 MAIN 使用类型、枚举与时间区间校验、跨公司与会议状态门禁
 * （CANCELLED/COMPLETED 不允许新增/编辑/移除）、禁止变更所属会议、幂等重放、列表/明细 VO 快照映射。
 */
class MeetingRoomRelServiceImplGuardTest extends MeetingCoreGuardTestBase {

    private MeetingRoomRelTxService txService;

    private MeetingRoomRelMapper roomRelMapper;

    private MeetingInfoMapper meetingInfoMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private MeetingRoomRelServiceImpl service;

    private final LocalDateTime start = LocalDateTime.of(2026, 12, 20, 9, 0);

    private final LocalDateTime end = LocalDateTime.of(2026, 12, 20, 11, 0);

    @BeforeEach
    void setUp() {
        txService = mock(MeetingRoomRelTxService.class);
        roomRelMapper = mock(MeetingRoomRelMapper.class);
        meetingInfoMapper = mock(MeetingInfoMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new MeetingRoomRelServiceImpl(txService, roomRelMapper, meetingInfoMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("key")).thenReturn("key");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private MeetingInfo meeting(long companyId, String status) {
        MeetingInfo meeting = new MeetingInfo();
        meeting.setId(10L);
        meeting.setCompanyId(companyId);
        meeting.setMeetingNo("GAD-MT000001");
        meeting.setStatus(status);
        return meeting;
    }

    private MeetingRoomRel rel(long id, long meetingId, long roomId) {
        MeetingRoomRel rel = new MeetingRoomRel();
        rel.setId(id);
        rel.setMeetingId(meetingId);
        rel.setRoomId(roomId);
        rel.setLayoutId(9L);
        rel.setUsageType("MAIN");
        rel.setStartAt(start);
        rel.setEndAt(end);
        rel.setRoomNameSnapshot("一号会议室");
        rel.setLocationSnapshot(7L);
        rel.setCapacitySnapshot(10);
        rel.setCreatedAt(start.minusDays(1));
        return rel;
    }

    private MeetingRoomRelUpsertRequest request(Long meetingId, Long roomId, Long layoutId) {
        MeetingRoomRelUpsertRequest request = new MeetingRoomRelUpsertRequest();
        request.setCompanyId(1L);
        request.setMeetingId(meetingId);
        request.setRoomId(roomId);
        request.setLayoutId(layoutId);
        request.setStartAt(start);
        request.setEndAt(end);
        return request;
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_defaultsUsageTypeMainAndDelegates() {
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L, "PLANNED"));
        when(txService.create(any(MeetingInfo.class), any(MeetingRoomRel.class), any(), anyString(), anyString()))
                .thenReturn(80L);
        MeetingRoomRelUpsertRequest request = request(10L, 5L, 9L);

        String result = service.create(request, "key");

        assertEquals("80", result);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<MeetingRoomRel> relCaptor = ArgumentCaptor.forClass(MeetingRoomRel.class);
        verify(txService).create(any(MeetingInfo.class), relCaptor.capture(), eq(operator), eq("key"), anyString());
        MeetingRoomRel saved = relCaptor.getValue();
        assertEquals(10L, saved.getMeetingId());
        assertEquals(5L, saved.getRoomId());
        assertEquals(9L, saved.getLayoutId());
        assertEquals("MAIN", saved.getUsageType());
        assertEquals(start, saved.getStartAt());
        assertEquals(end, saved.getEndAt());
    }

    @Test
    void create_validatesUsageTypeRoomIdAndTimeRange() {
        MeetingRoomRelUpsertRequest badUsage = request(10L, 5L, null);
        badUsage.setUsageType("VIP");
        assertEquals("会议室使用类型不正确：VIP",
                assertThrows(ServiceException.class, () -> service.create(badUsage, "key")).getMessage());

        MeetingRoomRelUpsertRequest badRoom = request(10L, null, null);
        assertEquals("会议室ID不能为空",
                assertThrows(ServiceException.class, () -> service.create(badRoom, "key")).getMessage());

        MeetingRoomRelUpsertRequest badTime = request(10L, 5L, null);
        badTime.setEndAt(start);
        assertEquals("会议室使用开始时间必须早于会议室使用结束时间",
                assertThrows(ServiceException.class, () -> service.create(badTime, "key")).getMessage());
    }

    @Test
    void create_blocksCancelledOrCompletedMeeting() {
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L, "CANCELLED"));
        assertEquals("正式会议当前状态不允许新增会议室关联：CANCELLED",
                assertThrows(ServiceException.class, () -> service.create(request(10L, 5L, null), "key")).getMessage());

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L, "COMPLETED"));
        assertEquals("正式会议当前状态不允许新增会议室关联：COMPLETED",
                assertThrows(ServiceException.class, () -> service.create(request(10L, 5L, null), "key")).getMessage());
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsCrossCompanyMeetingAndReplaysIdempotentResult() {
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(2L, "PLANNED"));
        assertEquals("正式会议不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.create(request(10L, 5L, null), "key")).getMessage());

        when(idempotencyGuard.findReplayResult(eq("GAD_MEETING_ROOM_REL"), eq("key"), anyString())).thenReturn(77L);
        assertEquals("77", service.create(request(10L, 5L, null), "key"));
        verify(txService, never()).create(any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 编辑 / 移除

    @Test
    void update_rejectsMeetingChangeAndDelegatesPatch() {
        when(roomRelMapper.selectById(80L)).thenReturn(rel(80L, 10L, 5L));
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L, "READY"));

        MeetingRoomRelUpsertRequest otherMeeting = request(11L, 5L, 9L);
        assertEquals("会议会议室关联不允许变更所属会议",
                assertThrows(ServiceException.class, () -> service.update(80L, otherMeeting, "key")).getMessage());

        MeetingRoomRelUpsertRequest valid = request(10L, 6L, null);
        valid.setUsageType("branch");
        service.update(80L, valid, "key");

        ArgumentCaptor<MeetingRoomRel> patchCaptor = ArgumentCaptor.forClass(MeetingRoomRel.class);
        verify(txService).update(any(MeetingInfo.class), any(MeetingRoomRel.class), patchCaptor.capture(),
                eq(operator), eq("key"), anyString());
        MeetingRoomRel patch = patchCaptor.getValue();
        assertEquals(6L, patch.getRoomId());
        assertEquals("BRANCH", patch.getUsageType());
        assertEquals(start, patch.getStartAt());
    }

    @Test
    void update_and_remove_verifyCompanyAndMeetingStatus() {
        MeetingRoomRel existing = rel(80L, 10L, 5L);
        when(roomRelMapper.selectById(80L)).thenReturn(existing);
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(2L, "PLANNED"));

        assertEquals("会议会议室关联不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.remove(1L, 80L, "key")).getMessage());
        assertEquals("会议会议室关联不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.update(80L, request(10L, 6L, null), "key"))
                        .getMessage());

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L, "COMPLETED"));
        assertEquals("正式会议当前状态不允许移除会议室关联：COMPLETED",
                assertThrows(ServiceException.class, () -> service.remove(1L, 80L, "key")).getMessage());

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L, "POSTPONED"));
        service.remove(1L, 80L, "key");
        verify(txService).remove(any(MeetingInfo.class), eq(existing), eq(operator), eq("key"), anyString());
    }

    // ------------------------------------------------------------ 查询

    @Test
    void list_validatesMeetingAndMapsSnapshotFields() {
        MeetingRoomRelQuery query = new MeetingRoomRelQuery();
        query.setCompanyId(1L);
        query.setMeetingId(10L);
        query.setUsageType("main");
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L, "PLANNED"));
        when(roomRelMapper.selectList(any())).thenReturn(List.of(rel(80L, 10L, 5L)));

        List<MeetingRoomRelVO> rows = service.list(query);

        assertEquals(1, rows.size());
        MeetingRoomRelVO vo = rows.get(0);
        assertEquals("80", vo.getId());
        assertEquals("10", vo.getMeetingId());
        assertEquals("5", vo.getRoomId());
        assertEquals("9", vo.getLayoutId());
        assertEquals("MAIN", vo.getUsageType());
        assertEquals("2026-12-20 09:00:00", vo.getStartAt());
        assertEquals("2026-12-20 11:00:00", vo.getEndAt());
        assertEquals("一号会议室", vo.getRoomNameSnapshot());
        assertEquals("7", vo.getLocationSnapshot());
        assertEquals(10, vo.getCapacitySnapshot());
    }

    @Test
    void list_and_detail_requireAccessibleMeeting() {
        MeetingRoomRelQuery noMeeting = new MeetingRoomRelQuery();
        noMeeting.setCompanyId(1L);
        assertEquals("会议ID不能为空",
                assertThrows(ServiceException.class, () -> service.list(noMeeting)).getMessage());

        MeetingRoomRelQuery crossCompany = new MeetingRoomRelQuery();
        crossCompany.setCompanyId(1L);
        crossCompany.setMeetingId(10L);
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(2L, "PLANNED"));
        assertEquals("正式会议不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.list(crossCompany)).getMessage());

        when(roomRelMapper.selectById(80L)).thenReturn(rel(80L, 10L, 5L));
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(2L, "PLANNED"));
        assertEquals("会议会议室关联不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.detail(1L, 80L)).getMessage());

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L, "PLANNED"));
        MeetingRoomRelVO vo = service.detail(1L, 80L);
        assertEquals("80", vo.getId());
        assertEquals("一号会议室", vo.getRoomNameSnapshot());
    }
}
