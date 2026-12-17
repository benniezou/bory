package com.bory.gad.meeting.core;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.core.constants.MeetingCoreConstants;
import com.bory.gad.meeting.core.domain.MeetingAttendee;
import com.bory.gad.meeting.core.domain.MeetingInfo;
import com.bory.gad.meeting.core.mapper.MeetingAttendeeMapper;
import com.bory.gad.meeting.core.service.impl.MeetingAttendeeHistoryRecorder;
import com.bory.gad.meeting.core.service.impl.MeetingAttendeeTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 参会人员写事务守卫：同会议同 INTERNAL 员工 / 同 EXTERNAL 访客重复拒绝、
 * 新建初始化 PENDING/NOT_CHECKED 并同事务追加 ADD 历史与状态审计、会议 CANCELLED/COMPLETED 禁止新增、
 * 编辑无角色变更不写历史 / 角色变更写 ROLE_CHANGE（前后快照）、移除写 REMOVE 历史、
 * 邀请/出勤状态变更追加 STATUS_CHANGE 历史、CAS 0 行 → 409 且不落历史/审计/幂等记录。
 */
class MeetingAttendeeTxServiceGuardTest extends MeetingCoreGuardTestBase {

    private static final String BIZ = MeetingCoreConstants.BIZ_ATTENDEE;

    private MeetingAttendeeMapper attendeeMapper;

    private MeetingAttendeeHistoryRecorder historyRecorder;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private MeetingAttendeeTxService txService;

    @BeforeEach
    void setUp() {
        attendeeMapper = mock(MeetingAttendeeMapper.class);
        historyRecorder = mock(MeetingAttendeeHistoryRecorder.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new MeetingAttendeeTxService(attendeeMapper, historyRecorder, auditTrail, idempotencyGuard);
        when(attendeeMapper.selectCount(any())).thenReturn(0L);
        when(attendeeMapper.insert(any(MeetingAttendee.class))).thenAnswer(invocation -> {
            MeetingAttendee inserted = invocation.getArgument(0);
            inserted.setId(90L);
            return 1;
        });
        when(attendeeMapper.update(isNull(), any())).thenReturn(1);
        when(attendeeMapper.delete(any())).thenReturn(1);
    }

    private MeetingInfo meeting(String status) {
        MeetingInfo meeting = new MeetingInfo();
        meeting.setId(10L);
        meeting.setCompanyId(1L);
        meeting.setMeetingNo("GAD-MT000001");
        meeting.setStatus(status);
        return meeting;
    }

    private MeetingAttendee newAttendee(String type, Long employeeId, Long visitorId, String name) {
        MeetingAttendee attendee = new MeetingAttendee();
        attendee.setCompanyId(1L);
        attendee.setMeetingId(10L);
        attendee.setAttendeeType(type);
        attendee.setEmployeeId(employeeId);
        attendee.setVisitorId(visitorId);
        attendee.setAttendeeName(name);
        attendee.setDeptId(4L);
        attendee.setAttendeeRole("ATTENDEE");
        attendee.setIsRequired(1);
        return attendee;
    }

    private MeetingAttendee existing(String invitationStatus, String attendanceStatus, String role) {
        MeetingAttendee attendee = newAttendee("INTERNAL", 5L, null, "张三");
        attendee.setId(90L);
        attendee.setInvitationStatus(invitationStatus);
        attendee.setAttendanceStatus(attendanceStatus);
        attendee.setAttendeeRole(role);
        return attendee;
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_internalSuccess_initializesAppendsAddHistoryAuditsAndRecordsIdempotency() {
        MeetingAttendee attendee = newAttendee("INTERNAL", 5L, null, "张三");

        Long id = txService.create(meeting("PLANNED"), attendee, "初始新增", operator, "key", "fp");

        assertEquals(90L, id);
        ArgumentCaptor<MeetingAttendee> insertedCaptor = ArgumentCaptor.forClass(MeetingAttendee.class);
        verify(attendeeMapper).insert(insertedCaptor.capture());
        MeetingAttendee saved = insertedCaptor.getValue();
        assertEquals("PENDING", saved.getInvitationStatus());
        assertEquals("NOT_CHECKED", saved.getAttendanceStatus());
        assertNotNull(saved.getCreatedAt());
        assertNotNull(saved.getUpdatedAt());
        verify(historyRecorder).append(eq(10L), eq(90L), eq(MeetingCoreConstants.CHANGE_TYPE_ADD),
                isNull(), eq(saved), eq("初始新增"), eq(operator), any(LocalDateTime.class));
        verify(auditTrail).logStatus(1L, BIZ, 90L, StatusLog.DIM_BUSINESS, null,
                MeetingCoreConstants.INVITATION_STATUS_PENDING, MeetingCoreConstants.ACTION_CREATE,
                operator, "初始新增");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 90L, 1L, 2L);
    }

    @Test
    void create_internalDuplicateEmployeeRejected() {
        when(attendeeMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class, () -> txService.create(
                meeting("PLANNED"), newAttendee("INTERNAL", 5L, null, "张三"), "新增", operator, "key", "fp"));

        assertEquals("该内部员工已在本会议参会人员中", ex.getMessage());
        verify(attendeeMapper, never()).insert(any(MeetingAttendee.class));
        verify(historyRecorder, never()).append(any(), any(), any(), any(), any(), any(), any(), any());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void create_externalDuplicateVisitorRejectedButNullVisitorAllowed() {
        when(attendeeMapper.selectCount(any())).thenReturn(1L);
        ServiceException ex = assertThrows(ServiceException.class, () -> txService.create(
                meeting("PLANNED"), newAttendee("EXTERNAL", null, 99L, "外部嘉宾"), "新增", operator, "key", "fp"));
        assertEquals("该外部访客已在本会议参会人员中", ex.getMessage());
        verify(attendeeMapper, never()).insert(any(MeetingAttendee.class));

        when(attendeeMapper.selectCount(any())).thenReturn(0L);
        Long id = txService.create(meeting("PLANNED"), newAttendee("EXTERNAL", null, null, "外部嘉宾"),
                null, operator, "key", "fp");
        assertEquals(90L, id);
        verify(attendeeMapper).insert(any(MeetingAttendee.class));
    }

    @Test
    void create_rejectsBlockedMeetingStatusBeforeDuplicateCheck() {
        ServiceException ex = assertThrows(ServiceException.class, () -> txService.create(
                meeting("CANCELLED"), newAttendee("INTERNAL", 5L, null, "张三"), "新增", operator, "key", "fp"));

        assertEquals("正式会议当前状态不允许新增参会人员：CANCELLED", ex.getMessage());
        verify(attendeeMapper, never()).selectCount(any());
        verify(attendeeMapper, never()).insert(any(MeetingAttendee.class));
        verify(historyRecorder, never()).append(any(), any(), any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ 编辑

    @Test
    void update_withoutRoleChangeAuditsUpdateAndSkipsHistory() {
        MeetingAttendee existing = existing("INVITED", "NOT_CHECKED", "ATTENDEE");
        MeetingAttendee patch = new MeetingAttendee();
        patch.setAttendeeName("张三丰");
        patch.setDeptId(6L);
        patch.setAttendeeRole("ATTENDEE");
        patch.setIsRequired(1);

        txService.update(existing, patch, false, null, operator, "key", "fp");

        verify(attendeeMapper).update(isNull(), any());
        verify(historyRecorder, never()).append(any(), any(), any(), any(), any(), any(), any(), any());
        verify(auditTrail).logStatus(1L, BIZ, 90L, StatusLog.DIM_BUSINESS,
                "ATTENDEE", "ATTENDEE", MeetingCoreConstants.ACTION_UPDATE, operator, "编辑参会人员");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 90L, 1L, 2L);
    }

    @Test
    void update_roleChanged_appendsRoleChangeHistoryWithBeforeAndAfterSnapshots() {
        MeetingAttendee existing = existing("INVITED", "NOT_CHECKED", "ATTENDEE");
        MeetingAttendee patch = new MeetingAttendee();
        patch.setAttendeeName("张三丰");
        patch.setDeptId(4L);
        patch.setAttendeeRole("CHAIRMAN");
        patch.setIsRequired(1);

        txService.update(existing, patch, true, "调整角色", operator, "key", "fp");

        ArgumentCaptor<MeetingAttendee> beforeCaptor = ArgumentCaptor.forClass(MeetingAttendee.class);
        ArgumentCaptor<MeetingAttendee> afterCaptor = ArgumentCaptor.forClass(MeetingAttendee.class);
        verify(historyRecorder).append(eq(10L), eq(90L), eq(MeetingCoreConstants.CHANGE_TYPE_ROLE_CHANGE),
                beforeCaptor.capture(), afterCaptor.capture(), eq("调整角色"), eq(operator),
                any(LocalDateTime.class));
        MeetingAttendee before = beforeCaptor.getValue();
        MeetingAttendee after = afterCaptor.getValue();
        assertEquals("ATTENDEE", before.getAttendeeRole());
        assertEquals("张三", before.getAttendeeName());
        assertEquals("CHAIRMAN", after.getAttendeeRole());
        assertEquals("张三丰", after.getAttendeeName());
        assertEquals("INVITED", after.getInvitationStatus());
        assertEquals("NOT_CHECKED", after.getAttendanceStatus());
        verify(auditTrail).logStatus(1L, BIZ, 90L, StatusLog.DIM_BUSINESS,
                "ATTENDEE", "CHAIRMAN", MeetingCoreConstants.ACTION_ROLE_CHANGE, operator, "调整角色");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 90L, 1L, 2L);
    }

    @Test
    void update_zeroRowsThrowsConflictAndSkipsHistoryAndAudit() {
        when(attendeeMapper.update(isNull(), any())).thenReturn(0);
        MeetingAttendee existing = existing("INVITED", "NOT_CHECKED", "ATTENDEE");
        MeetingAttendee patch = new MeetingAttendee();
        patch.setAttendeeName("张三丰");
        patch.setAttendeeRole("CHAIRMAN");
        patch.setIsRequired(1);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.update(existing, patch, true, "调整角色", operator, "key", "fp"));

        assertEquals(409, ex.getCode().intValue());
        verify(historyRecorder, never()).append(any(), any(), any(), any(), any(), any(), any(), any());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ 移除

    @Test
    void remove_deletesAppendsRemoveHistoryAndAudits() {
        MeetingAttendee existing = existing("INVITED", "NOT_CHECKED", "ATTENDEE");

        txService.remove(existing, "不再参会", operator, "key", "fp");

        verify(attendeeMapper).delete(any());
        ArgumentCaptor<MeetingAttendee> beforeCaptor = ArgumentCaptor.forClass(MeetingAttendee.class);
        ArgumentCaptor<MeetingAttendee> afterCaptor = ArgumentCaptor.forClass(MeetingAttendee.class);
        verify(historyRecorder).append(eq(10L), eq(90L), eq(MeetingCoreConstants.CHANGE_TYPE_REMOVE),
                beforeCaptor.capture(), afterCaptor.capture(), eq("不再参会"), eq(operator),
                any(LocalDateTime.class));
        assertEquals("张三", beforeCaptor.getValue().getAttendeeName());
        assertEquals("张三", afterCaptor.getValue().getAttendeeName());
        verify(auditTrail).logStatus(1L, BIZ, 90L, StatusLog.DIM_BUSINESS,
                MeetingCoreConstants.AUDIT_VIRTUAL_ACTIVE, MeetingCoreConstants.AUDIT_VIRTUAL_REMOVED,
                MeetingCoreConstants.ACTION_REMOVE, operator, "不再参会");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 90L, 1L, 2L);
    }

    @Test
    void remove_zeroRowsThrowsConflictAndSkipsHistory() {
        when(attendeeMapper.delete(any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.remove(existing("INVITED", "NOT_CHECKED", "ATTENDEE"), null, operator, "key", "fp"));

        assertEquals(409, ex.getCode().intValue());
        verify(historyRecorder, never()).append(any(), any(), any(), any(), any(), any(), any(), any());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ 邀请 / 出勤状态

    @Test
    void changeInvitationStatus_appendsStatusChangeHistoryAndAudits() {
        MeetingAttendee existing = existing("PENDING", "NOT_CHECKED", "ATTENDEE");

        txService.changeInvitationStatus(existing, "INVITED", "发送邀请",
                MeetingCoreConstants.ACTION_INVITE, operator, "key", "fp");

        ArgumentCaptor<MeetingAttendee> beforeCaptor = ArgumentCaptor.forClass(MeetingAttendee.class);
        ArgumentCaptor<MeetingAttendee> afterCaptor = ArgumentCaptor.forClass(MeetingAttendee.class);
        verify(historyRecorder).append(eq(10L), eq(90L), eq(MeetingCoreConstants.CHANGE_TYPE_STATUS_CHANGE),
                beforeCaptor.capture(), afterCaptor.capture(), eq("发送邀请"), eq(operator),
                any(LocalDateTime.class));
        assertEquals("PENDING", beforeCaptor.getValue().getInvitationStatus());
        assertEquals("INVITED", afterCaptor.getValue().getInvitationStatus());
        verify(auditTrail).logStatus(1L, BIZ, 90L, StatusLog.DIM_BUSINESS,
                "PENDING", "INVITED", MeetingCoreConstants.ACTION_INVITE, operator, "发送邀请");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 90L, 1L, 2L);
    }

    @Test
    void changeInvitationStatus_zeroRowsThrowsConflict() {
        when(attendeeMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.changeInvitationStatus(existing("PENDING", "NOT_CHECKED", "ATTENDEE"),
                        "INVITED", "发送邀请", MeetingCoreConstants.ACTION_INVITE, operator, "key", "fp"));

        assertEquals(409, ex.getCode().intValue());
        verify(historyRecorder, never()).append(any(), any(), any(), any(), any(), any(), any(), any());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void changeAttendanceStatus_setsTimesAndAppendsStatusChangeHistory() {
        MeetingAttendee existing = existing("ACCEPTED", "NOT_CHECKED", "ATTENDEE");
        LocalDateTime checkInAt = LocalDateTime.of(2026, 12, 20, 9, 5);

        txService.changeAttendanceStatus(existing, "PRESENT", checkInAt, null, "参会签到",
                operator, "key", "fp");

        ArgumentCaptor<MeetingAttendee> beforeCaptor = ArgumentCaptor.forClass(MeetingAttendee.class);
        ArgumentCaptor<MeetingAttendee> afterCaptor = ArgumentCaptor.forClass(MeetingAttendee.class);
        verify(historyRecorder).append(eq(10L), eq(90L), eq(MeetingCoreConstants.CHANGE_TYPE_STATUS_CHANGE),
                beforeCaptor.capture(), afterCaptor.capture(), eq("参会签到"), eq(operator),
                any(LocalDateTime.class));
        assertEquals("NOT_CHECKED", beforeCaptor.getValue().getAttendanceStatus());
        assertNull(beforeCaptor.getValue().getCheckInAt());
        assertEquals("PRESENT", afterCaptor.getValue().getAttendanceStatus());
        assertEquals(checkInAt, afterCaptor.getValue().getCheckInAt());
        assertNull(afterCaptor.getValue().getCheckOutAt());
        verify(auditTrail).logStatus(1L, BIZ, 90L, StatusLog.DIM_BUSINESS,
                "NOT_CHECKED", "PRESENT", MeetingCoreConstants.ACTION_ATTENDANCE, operator, "参会签到");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 90L, 1L, 2L);
    }

    @Test
    void changeAttendanceStatus_checkOutKeepsStatusAndRecordsCheckOutTime() {
        MeetingAttendee existing = existing("ACCEPTED", "PRESENT", "ATTENDEE");
        LocalDateTime checkInAt = LocalDateTime.of(2026, 12, 20, 9, 0);
        LocalDateTime checkOutAt = LocalDateTime.of(2026, 12, 20, 11, 0);
        existing.setCheckInAt(checkInAt);

        txService.changeAttendanceStatus(existing, "PRESENT", null, checkOutAt, "参会签退",
                operator, "key", "fp");

        ArgumentCaptor<MeetingAttendee> afterCaptor = ArgumentCaptor.forClass(MeetingAttendee.class);
        verify(historyRecorder).append(eq(10L), eq(90L), eq(MeetingCoreConstants.CHANGE_TYPE_STATUS_CHANGE),
                eq(existing), afterCaptor.capture(), eq("参会签退"), eq(operator), any(LocalDateTime.class));
        MeetingAttendee after = afterCaptor.getValue();
        assertEquals("PRESENT", after.getAttendanceStatus());
        assertEquals(checkInAt, after.getCheckInAt());
        assertEquals(checkOutAt, after.getCheckOutAt());
        verify(auditTrail).logStatus(1L, BIZ, 90L, StatusLog.DIM_BUSINESS,
                "PRESENT", "PRESENT", MeetingCoreConstants.ACTION_ATTENDANCE, operator, "参会签退");

        when(attendeeMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.changeAttendanceStatus(existing, "PRESENT", null, checkOutAt, "参会签退",
                        operator, "key2", "fp2"));
        assertEquals(409, ex.getCode().intValue());
        verify(historyRecorder, times(1)).append(any(), any(), any(), any(), any(), any(), any(), any());
    }
}
