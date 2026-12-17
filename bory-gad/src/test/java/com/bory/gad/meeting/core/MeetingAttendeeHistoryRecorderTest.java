package com.bory.gad.meeting.core;

import com.bory.common.exception.ServiceException;
import com.bory.gad.meeting.core.domain.MeetingAttendee;
import com.bory.gad.meeting.core.domain.MeetingAttendeeHistory;
import com.bory.gad.meeting.core.mapper.MeetingAttendeeHistoryMapper;
import com.bory.gad.meeting.core.service.impl.MeetingAttendeeHistoryRecorder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * 参会人员变更历史追加器守卫：ADD（before 为空，after 完整快照）、ROLE_CHANGE/STATUS_CHANGE（前后双快照）、
 * REMOVE（after 非空约束下复用最终快照）、变更原因截断/空值归一、参数校验与快照字段完整性。
 */
class MeetingAttendeeHistoryRecorderTest extends MeetingCoreGuardTestBase {

    private MeetingAttendeeHistoryMapper historyMapper;

    private MeetingAttendeeHistoryRecorder recorder;

    private final LocalDateTime operatedAt = LocalDateTime.of(2026, 12, 20, 9, 5);

    @BeforeEach
    void setUp() {
        historyMapper = mock(MeetingAttendeeHistoryMapper.class);
        recorder = new MeetingAttendeeHistoryRecorder(historyMapper);
    }

    private MeetingAttendee attendee(String role) {
        MeetingAttendee attendee = new MeetingAttendee();
        attendee.setId(90L);
        attendee.setCompanyId(1L);
        attendee.setMeetingId(10L);
        attendee.setAttendeeType("INTERNAL");
        attendee.setEmployeeId(5L);
        attendee.setAttendeeName("张三");
        attendee.setDeptId(4L);
        attendee.setMobile("13800000000");
        attendee.setEmail("zhang@bory.com");
        attendee.setAttendeeRole(role);
        attendee.setIsRequired(1);
        attendee.setInvitationStatus("PENDING");
        attendee.setAttendanceStatus("NOT_CHECKED");
        attendee.setRemark("首次参会");
        return attendee;
    }

    @Test
    void append_addWithNullBefore_serializesAfterSnapshotOnly() {
        MeetingAttendee after = attendee("ATTENDEE");

        MeetingAttendeeHistory history = recorder.append(10L, 90L, "ADD", null, after, " 新增 ", operator,
                operatedAt);

        assertNull(history.getBeforeSnapshot());
        assertNotNull(history.getAfterSnapshot());
        assertTrue(history.getAfterSnapshot().contains("\"attendeeName\":\"张三\""));
        assertTrue(history.getAfterSnapshot().contains("\"id\":\"90\""));
        assertTrue(history.getAfterSnapshot().contains("\"employeeId\":\"5\""));
        assertTrue(history.getAfterSnapshot().contains("\"attendeeRole\":\"ATTENDEE\""));
        assertEquals("ADD", history.getChangeType());
        assertEquals(10L, history.getMeetingId());
        assertEquals(90L, history.getAttendeeId());
        assertEquals("新增", history.getChangeReason());
        assertEquals(2L, history.getOperatorId());
        assertEquals(operatedAt, history.getOperatedAt());
        assertEquals(operatedAt, history.getCreatedAt());
        verify(historyMapper).insert(history);
    }

    @Test
    void append_roleChange_serializesBeforeAndAfterSnapshots() {
        MeetingAttendee before = attendee("ATTENDEE");
        MeetingAttendee after = attendee("CHAIRMAN");

        MeetingAttendeeHistory history = recorder.append(10L, 90L, "ROLE_CHANGE", before, after, "调整角色",
                operator, operatedAt);

        assertNotNull(history.getBeforeSnapshot());
        assertNotNull(history.getAfterSnapshot());
        assertTrue(history.getBeforeSnapshot().contains("\"attendeeRole\":\"ATTENDEE\""));
        assertTrue(history.getAfterSnapshot().contains("\"attendeeRole\":\"CHAIRMAN\""));
        assertFalse(history.getBeforeSnapshot().equals(history.getAfterSnapshot()));
        verify(historyMapper).insert(history);
    }

    @Test
    void append_removeKeepsAfterSnapshotRequired() {
        MeetingAttendee existing = attendee("ATTENDEE");

        MeetingAttendeeHistory history = recorder.append(10L, 90L, "REMOVE", existing, existing, "移除",
                operator, operatedAt);

        assertEquals(history.getBeforeSnapshot(), history.getAfterSnapshot());
        assertTrue(history.getAfterSnapshot().contains("\"attendeeName\":\"张三\""));
    }

    @Test
    void append_truncatesLongReasonAndNormalizesBlankReason() {
        MeetingAttendeeHistory longReason = recorder.append(10L, 90L, "STATUS_CHANGE", attendee("ATTENDEE"),
                attendee("ATTENDEE"), "x".repeat(1200), operator, operatedAt);
        assertEquals(1000, longReason.getChangeReason().length());

        MeetingAttendeeHistory blankReason = recorder.append(10L, 90L, "STATUS_CHANGE", attendee("ATTENDEE"),
                attendee("ATTENDEE"), "   ", operator, operatedAt);
        assertNull(blankReason.getChangeReason());
    }

    @Test
    void append_validatesIdsChangeTypeSnapshotAndOperator() {
        MeetingAttendee after = attendee("ATTENDEE");

        assertEquals("参会人员变更历史缺少会议ID", assertThrows(ServiceException.class,
                () -> recorder.append(null, 90L, "ADD", null, after, null, operator, operatedAt)).getMessage());
        assertEquals("参会人员变更历史缺少参会人员ID", assertThrows(ServiceException.class,
                () -> recorder.append(10L, null, "ADD", null, after, null, operator, operatedAt)).getMessage());
        assertEquals("参会人员变更类型不正确：MOVE", assertThrows(ServiceException.class,
                () -> recorder.append(10L, 90L, "MOVE", null, after, null, operator, operatedAt)).getMessage());
        assertEquals("参会人员快照不能为空", assertThrows(ServiceException.class,
                () -> recorder.append(10L, 90L, "ADD", null, null, null, operator, operatedAt)).getMessage());

        setOperator(0L);
        assertEquals("无法获取当前操作人，拒绝写入", assertThrows(ServiceException.class,
                () -> recorder.append(10L, 90L, "ADD", null, after, null, operator, operatedAt)).getMessage());
        verify(historyMapper, never()).insert(any(MeetingAttendeeHistory.class));
    }

    @Test
    void snapshotOf_containsAllExpectedKeysAndNormalizedValues() {
        Map<String, Object> snapshot = MeetingAttendeeHistoryRecorder.snapshotOf(attendee("HOST"));

        assertEquals(17, snapshot.size());
        assertEquals("90", snapshot.get("id"));
        assertEquals("1", snapshot.get("companyId"));
        assertEquals("10", snapshot.get("meetingId"));
        assertEquals("INTERNAL", snapshot.get("attendeeType"));
        assertEquals("5", snapshot.get("employeeId"));
        assertNull(snapshot.get("visitorId"));
        assertEquals("张三", snapshot.get("attendeeName"));
        assertEquals("4", snapshot.get("deptId"));
        assertEquals("13800000000", snapshot.get("mobile"));
        assertEquals("zhang@bory.com", snapshot.get("email"));
        assertEquals("HOST", snapshot.get("attendeeRole"));
        assertEquals(1, snapshot.get("isRequired"));
        assertEquals("PENDING", snapshot.get("invitationStatus"));
        assertEquals("NOT_CHECKED", snapshot.get("attendanceStatus"));
        assertNull(snapshot.get("checkInAt"));
        assertNull(snapshot.get("checkOutAt"));
        assertEquals("首次参会", snapshot.get("remark"));
        assertTrue(snapshot.containsKey("id") && snapshot.containsKey("remark"));
    }
}
