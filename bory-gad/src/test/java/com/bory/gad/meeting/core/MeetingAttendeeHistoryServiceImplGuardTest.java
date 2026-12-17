package com.bory.gad.meeting.core;

import com.bory.common.exception.ServiceException;
import com.bory.gad.meeting.core.domain.MeetingAttendee;
import com.bory.gad.meeting.core.domain.MeetingAttendeeHistory;
import com.bory.gad.meeting.core.domain.MeetingInfo;
import com.bory.gad.meeting.core.dto.MeetingAttendeeHistoryQuery;
import com.bory.gad.meeting.core.mapper.MeetingAttendeeHistoryMapper;
import com.bory.gad.meeting.core.mapper.MeetingAttendeeMapper;
import com.bory.gad.meeting.core.mapper.MeetingInfoMapper;
import com.bory.gad.meeting.core.service.impl.MeetingAttendeeHistoryServiceImpl;
import com.bory.gad.meeting.core.vo.MeetingAttendeeHistoryVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 参会人员变更历史查询守卫：必须指定会议ID或参会人员ID、按参会人员推导所属会议并校验归属、
 * 跨公司会议/参会人员拒绝、变更类型白名单与 VO 字段映射（含 before 为空、时间格式化）。
 */
class MeetingAttendeeHistoryServiceImplGuardTest extends MeetingCoreGuardTestBase {

    private MeetingAttendeeHistoryMapper historyMapper;

    private MeetingAttendeeMapper attendeeMapper;

    private MeetingInfoMapper meetingInfoMapper;

    private MeetingAttendeeHistoryServiceImpl service;

    @BeforeEach
    void setUp() {
        historyMapper = mock(MeetingAttendeeHistoryMapper.class);
        attendeeMapper = mock(MeetingAttendeeMapper.class);
        meetingInfoMapper = mock(MeetingInfoMapper.class);
        service = new MeetingAttendeeHistoryServiceImpl(historyMapper, attendeeMapper, meetingInfoMapper);
    }

    private MeetingInfo meeting(long companyId) {
        MeetingInfo meeting = new MeetingInfo();
        meeting.setId(10L);
        meeting.setCompanyId(companyId);
        return meeting;
    }

    private MeetingAttendee attendee(long companyId, long meetingId) {
        MeetingAttendee attendee = new MeetingAttendee();
        attendee.setId(90L);
        attendee.setCompanyId(companyId);
        attendee.setMeetingId(meetingId);
        return attendee;
    }

    private MeetingAttendeeHistoryQuery query(Long meetingId, Long attendeeId) {
        MeetingAttendeeHistoryQuery query = new MeetingAttendeeHistoryQuery();
        query.setCompanyId(1L);
        query.setMeetingId(meetingId);
        query.setAttendeeId(attendeeId);
        return query;
    }

    @Test
    void list_validatesQueryScopeAndChangeType() {
        assertEquals("查询条件不能为空",
                assertThrows(ServiceException.class, () -> service.list(null)).getMessage());

        MeetingAttendeeHistoryQuery noCompany = query(10L, null);
        noCompany.setCompanyId(null);
        assertEquals("缺少公司ID",
                assertThrows(ServiceException.class, () -> service.list(noCompany)).getMessage());

        assertEquals("查询参会人员变更历史时必须指定会议ID或参会人员ID",
                assertThrows(ServiceException.class, () -> service.list(query(null, null))).getMessage());

        MeetingAttendeeHistoryQuery badType = query(10L, null);
        badType.setChangeType("MOVE");
        assertEquals("变更类型不正确：MOVE",
                assertThrows(ServiceException.class, () -> service.list(badType)).getMessage());
        verify(historyMapper, never()).selectList(any());
    }

    @Test
    void list_byMeetingMapsVoFields() {
        MeetingAttendeeHistoryQuery query = query(10L, null);
        query.setChangeType("add");
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L));
        MeetingAttendeeHistory row = new MeetingAttendeeHistory();
        row.setId(60L);
        row.setMeetingId(10L);
        row.setAttendeeId(90L);
        row.setChangeType("ADD");
        row.setAfterSnapshot("{\"id\":\"90\"}");
        row.setChangeReason("新增");
        row.setOperatorId(2L);
        row.setOperatedAt(LocalDateTime.of(2026, 12, 20, 9, 5));
        row.setCreatedAt(LocalDateTime.of(2026, 12, 20, 9, 5));
        when(historyMapper.selectList(any())).thenReturn(List.of(row));

        List<MeetingAttendeeHistoryVO> rows = service.list(query);

        assertEquals(1, rows.size());
        MeetingAttendeeHistoryVO vo = rows.get(0);
        assertEquals("60", vo.getId());
        assertEquals("10", vo.getMeetingId());
        assertEquals("90", vo.getAttendeeId());
        assertEquals("ADD", vo.getChangeType());
        assertNull(vo.getBeforeSnapshot());
        assertEquals("{\"id\":\"90\"}", vo.getAfterSnapshot());
        assertEquals("新增", vo.getChangeReason());
        assertEquals("2", vo.getOperatorId());
        assertEquals("2026-12-20 09:05:00", vo.getOperatedAt());
        assertEquals("2026-12-20 09:05:00", vo.getCreatedAt());
    }

    @Test
    void list_byAttendeeDerivesMeetingAndValidatesCompanyAndRelation() {
        MeetingAttendeeHistoryQuery query = query(null, 90L);
        when(attendeeMapper.selectById(90L)).thenReturn(attendee(1L, 10L));
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L));
        when(historyMapper.selectList(any())).thenReturn(List.of());

        assertTrue(service.list(query).isEmpty());
        verify(meetingInfoMapper).selectById(10L);

        when(attendeeMapper.selectById(90L)).thenReturn(attendee(2L, 10L));
        assertEquals("参会人员不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.list(query)).getMessage());

        when(attendeeMapper.selectById(90L)).thenReturn(attendee(1L, 10L));
        assertEquals("参会人员不属于指定会议",
                assertThrows(ServiceException.class, () -> service.list(query(11L, 90L))).getMessage());
    }

    @Test
    void list_rejectsCrossCompanyOrMissingMeeting() {
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(2L));
        assertEquals("正式会议不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.list(query(10L, null))).getMessage());

        when(meetingInfoMapper.selectById(10L)).thenReturn(null);
        assertEquals("正式会议不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.list(query(10L, null))).getMessage());

        when(attendeeMapper.selectById(90L)).thenReturn(attendee(1L, 10L));
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(2L));
        assertEquals("正式会议不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.list(query(null, 90L))).getMessage());
    }

    @Test
    void list_returnsEmptyListWhenMapperReturnsNull() {
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L));
        when(historyMapper.selectList(any())).thenReturn(null);

        assertTrue(service.list(query(10L, null)).isEmpty());
    }
}
