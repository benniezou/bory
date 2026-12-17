package com.bory.gad.meeting.core;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.core.constants.MeetingCoreConstants;
import com.bory.gad.meeting.core.domain.MeetingAttendee;
import com.bory.gad.meeting.core.domain.MeetingInfo;
import com.bory.gad.meeting.core.dto.MeetingAttendeeActionRequest;
import com.bory.gad.meeting.core.dto.MeetingAttendeeAttendanceRequest;
import com.bory.gad.meeting.core.dto.MeetingAttendeeQuery;
import com.bory.gad.meeting.core.dto.MeetingAttendeeRespondRequest;
import com.bory.gad.meeting.core.dto.MeetingAttendeeUpsertRequest;
import com.bory.gad.meeting.core.mapper.MeetingAttendeeMapper;
import com.bory.gad.meeting.core.mapper.MeetingInfoMapper;
import com.bory.gad.meeting.core.service.impl.MeetingAttendeeServiceImpl;
import com.bory.gad.meeting.core.service.impl.MeetingAttendeeTxService;
import com.bory.gad.meeting.core.vo.MeetingAttendeeVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 参会人员编排守卫：INTERNAL/EXTERNAL 人员关联规则、默认角色/是否必须参会、枚举与会议状态门禁、
 * 编辑仅快照字段（类型/员工/访客/会议不可变，角色变更标记 roleChanged）、邀请/响应/出勤白名单流转。
 */
class MeetingAttendeeServiceImplGuardTest extends MeetingCoreGuardTestBase {

    private MeetingAttendeeTxService txService;

    private MeetingAttendeeMapper attendeeMapper;

    private MeetingInfoMapper meetingInfoMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private MeetingAttendeeServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(MeetingAttendeeTxService.class);
        attendeeMapper = mock(MeetingAttendeeMapper.class);
        meetingInfoMapper = mock(MeetingInfoMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new MeetingAttendeeServiceImpl(txService, attendeeMapper, meetingInfoMapper,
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

    private MeetingAttendee attendee(long id, long companyId, long meetingId, String type,
                                     String invitationStatus, String attendanceStatus, String role) {
        MeetingAttendee attendee = new MeetingAttendee();
        attendee.setId(id);
        attendee.setCompanyId(companyId);
        attendee.setMeetingId(meetingId);
        attendee.setAttendeeType(type);
        attendee.setEmployeeId("INTERNAL".equals(type) ? 5L : null);
        attendee.setVisitorId("EXTERNAL".equals(type) ? 99L : null);
        attendee.setAttendeeName("张三");
        attendee.setDeptId(4L);
        attendee.setMobile("13800000000");
        attendee.setEmail("zhang@bory.com");
        attendee.setAttendeeRole(role);
        attendee.setIsRequired(1);
        attendee.setInvitationStatus(invitationStatus);
        attendee.setAttendanceStatus(attendanceStatus);
        return attendee;
    }

    private MeetingAttendeeUpsertRequest internalRequest() {
        MeetingAttendeeUpsertRequest request = new MeetingAttendeeUpsertRequest();
        request.setCompanyId(1L);
        request.setMeetingId(10L);
        request.setAttendeeType("internal");
        request.setEmployeeId(5L);
        request.setAttendeeName("张三");
        request.setDeptId(4L);
        request.setMobile("13800000000");
        request.setEmail("zhang@bory.com");
        request.setChangeReason("新增参会人");
        return request;
    }

    private MeetingAttendeeUpsertRequest updateRequest() {
        MeetingAttendeeUpsertRequest request = new MeetingAttendeeUpsertRequest();
        request.setCompanyId(1L);
        request.setMeetingId(10L);
        request.setAttendeeName("张三丰");
        request.setDeptId(6L);
        request.setMobile("13900000000");
        request.setAttendeeRole("chairman");
        request.setIsRequired(0);
        return request;
    }

    private MeetingAttendeeAttendanceRequest attendance(String action) {
        MeetingAttendeeAttendanceRequest request = new MeetingAttendeeAttendanceRequest();
        request.setAction(action);
        return request;
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_internalDefaultsAndDelegates() {
        MeetingInfo meeting = meeting(1L, "PLANNED");
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting);
        when(txService.create(any(MeetingInfo.class), any(MeetingAttendee.class), any(), any(), anyString(),
                anyString())).thenReturn(90L);

        String result = service.create(internalRequest(), "key");

        assertEquals("90", result);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<MeetingAttendee> captor = ArgumentCaptor.forClass(MeetingAttendee.class);
        verify(txService).create(eq(meeting), captor.capture(), eq("新增参会人"), eq(operator), eq("key"),
                anyString());
        MeetingAttendee saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(10L, saved.getMeetingId());
        assertEquals("INTERNAL", saved.getAttendeeType());
        assertEquals(5L, saved.getEmployeeId());
        assertNull(saved.getVisitorId());
        assertEquals("张三", saved.getAttendeeName());
        assertEquals(4L, saved.getDeptId());
        assertEquals("13800000000", saved.getMobile());
        assertEquals("zhang@bory.com", saved.getEmail());
        assertEquals(MeetingCoreConstants.ATTENDEE_ROLE_DEFAULT, saved.getAttendeeRole());
        assertEquals(1, saved.getIsRequired());
    }

    @Test
    void create_validatesInternalExternalLinkage() {
        MeetingAttendeeUpsertRequest noEmployee = internalRequest();
        noEmployee.setEmployeeId(null);
        assertEquals("内部员工ID不能为空",
                assertThrows(ServiceException.class, () -> service.create(noEmployee, "key")).getMessage());

        MeetingAttendeeUpsertRequest internalWithVisitor = internalRequest();
        internalWithVisitor.setVisitorId(99L);
        assertEquals("内部参会人员不允许关联外部访客ID",
                assertThrows(ServiceException.class, () -> service.create(internalWithVisitor, "key")).getMessage());

        MeetingAttendeeUpsertRequest externalWithEmployee = internalRequest();
        externalWithEmployee.setAttendeeType("EXTERNAL");
        assertEquals("外部参会人员不允许关联内部员工ID",
                assertThrows(ServiceException.class, () -> service.create(externalWithEmployee, "key")).getMessage());
    }

    @Test
    void create_externalAllowsOptionalVisitor() {
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L, "READY"));
        when(txService.create(any(MeetingInfo.class), any(MeetingAttendee.class), any(),
                any(), anyString(), anyString())).thenReturn(92L);
        MeetingAttendeeUpsertRequest request = internalRequest();
        request.setAttendeeType("external");
        request.setEmployeeId(null);
        request.setVisitorId(99L);

        assertEquals("92", service.create(request, "key"));

        ArgumentCaptor<MeetingAttendee> captor = ArgumentCaptor.forClass(MeetingAttendee.class);
        verify(txService).create(any(MeetingInfo.class), captor.capture(), any(), any(), eq("key"), anyString());
        MeetingAttendee saved = captor.getValue();
        assertEquals("EXTERNAL", saved.getAttendeeType());
        assertNull(saved.getEmployeeId());
        assertEquals(99L, saved.getVisitorId());
    }

    @Test
    void create_validatesEnumsNameFlagAndBlockedMeetingStatus() {
        MeetingAttendeeUpsertRequest badType = internalRequest();
        badType.setAttendeeType("ROBOT");
        assertEquals("参会人员类型不正确：ROBOT",
                assertThrows(ServiceException.class, () -> service.create(badType, "key")).getMessage());

        MeetingAttendeeUpsertRequest noName = internalRequest();
        noName.setAttendeeName(" ");
        assertEquals("参会人姓名不能为空",
                assertThrows(ServiceException.class, () -> service.create(noName, "key")).getMessage());

        MeetingAttendeeUpsertRequest badFlag = internalRequest();
        badFlag.setIsRequired(2);
        assertEquals("是否必须参会只能为 0 或 1",
                assertThrows(ServiceException.class, () -> service.create(badFlag, "key")).getMessage());

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L, "CANCELLED"));
        assertEquals("正式会议当前状态不允许新增参会人员：CANCELLED",
                assertThrows(ServiceException.class, () -> service.create(internalRequest(), "key")).getMessage());
        verify(txService, never()).create(any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void create_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(MeetingCoreConstants.BIZ_ATTENDEE), eq("key"), anyString()))
                .thenReturn(91L);

        assertEquals("91", service.create(internalRequest(), "key"));
        verify(txService, never()).create(any(), any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 编辑 / 移除

    @Test
    void update_editsSnapshotFieldsAndFlagsRoleChange() {
        MeetingAttendee existing = attendee(90L, 1L, 10L, "INTERNAL", "INVITED", "NOT_CHECKED", "ATTENDEE");
        when(attendeeMapper.selectById(90L)).thenReturn(existing);
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L, "PLANNED"));

        service.update(90L, updateRequest(), "key");

        ArgumentCaptor<MeetingAttendee> patchCaptor = ArgumentCaptor.forClass(MeetingAttendee.class);
        verify(txService).update(eq(existing), patchCaptor.capture(), eq(true), isNull(), eq(operator), eq("key"),
                anyString());
        MeetingAttendee patch = patchCaptor.getValue();
        assertEquals("张三丰", patch.getAttendeeName());
        assertEquals(6L, patch.getDeptId());
        assertEquals("13900000000", patch.getMobile());
        assertNull(patch.getEmail());
        assertEquals("CHAIRMAN", patch.getAttendeeRole());
        assertEquals(0, patch.getIsRequired());
    }

    @Test
    void update_keepsRoleAndRequiredWhenOmitted() {
        MeetingAttendee existing = attendee(90L, 1L, 10L, "INTERNAL", "PENDING", "NOT_CHECKED", "HOST");
        when(attendeeMapper.selectById(90L)).thenReturn(existing);
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L, "PLANNED"));
        MeetingAttendeeUpsertRequest request = updateRequest();
        request.setAttendeeRole(null);
        request.setIsRequired(null);

        service.update(90L, request, "key");

        ArgumentCaptor<MeetingAttendee> patchCaptor = ArgumentCaptor.forClass(MeetingAttendee.class);
        verify(txService).update(eq(existing), patchCaptor.capture(), eq(false), isNull(), eq(operator), eq("key"),
                anyString());
        assertEquals("HOST", patchCaptor.getValue().getAttendeeRole());
        assertEquals(1, patchCaptor.getValue().getIsRequired());
    }

    @Test
    void update_rejectsImmutableLinkageChanges() {
        MeetingAttendee existing = attendee(90L, 1L, 10L, "INTERNAL", "PENDING", "NOT_CHECKED", "ATTENDEE");
        when(attendeeMapper.selectById(90L)).thenReturn(existing);
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L, "PLANNED"));

        MeetingAttendeeUpsertRequest typeChange = updateRequest();
        typeChange.setAttendeeType("EXTERNAL");
        assertEquals("参会人员类型创建后不允许修改",
                assertThrows(ServiceException.class, () -> service.update(90L, typeChange, "key")).getMessage());

        MeetingAttendeeUpsertRequest employeeChange = updateRequest();
        employeeChange.setEmployeeId(6L);
        assertEquals("参会人员关联的内部员工创建后不允许修改",
                assertThrows(ServiceException.class, () -> service.update(90L, employeeChange, "key")).getMessage());

        MeetingAttendeeUpsertRequest visitorChange = updateRequest();
        visitorChange.setVisitorId(99L);
        assertEquals("参会人员关联的外部访客创建后不允许修改",
                assertThrows(ServiceException.class, () -> service.update(90L, visitorChange, "key")).getMessage());

        MeetingAttendeeUpsertRequest meetingChange = updateRequest();
        meetingChange.setMeetingId(11L);
        assertEquals("参会人员所属会议创建后不允许修改",
                assertThrows(ServiceException.class, () -> service.update(90L, meetingChange, "key")).getMessage());
        verify(txService, never()).update(any(), any(), anyBoolean(), any(), any(), anyString(), anyString());
    }

    @Test
    void remove_delegatesTrimmedReason() {
        MeetingAttendee existing = attendee(90L, 1L, 10L, "INTERNAL", "INVITED", "NOT_CHECKED", "ATTENDEE");
        when(attendeeMapper.selectById(90L)).thenReturn(existing);
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L, "PLANNED"));

        service.remove(1L, 90L, " 不再参会 ", "key");
        verify(txService).remove(eq(existing), eq("不再参会"), eq(operator), eq("key"), anyString());

        service.remove(1L, 90L, "  ", "key");
        verify(txService).remove(eq(existing), isNull(), eq(operator), eq("key"), anyString());

        when(attendeeMapper.selectById(90L)).thenReturn(attendee(90L, 2L, 10L, "INTERNAL", "INVITED",
                "NOT_CHECKED", "ATTENDEE"));
        assertEquals("参会人员不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.remove(1L, 90L, null, "key")).getMessage());
    }

    // ------------------------------------------------------------ 邀请 / 响应

    @Test
    void invite_allowedFromWhitelistAndBlockedWhenCancelled() {
        MeetingAttendee pending = attendee(90L, 1L, 10L, "INTERNAL", "PENDING", "NOT_CHECKED", "ATTENDEE");
        when(attendeeMapper.selectById(90L)).thenReturn(pending);
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L, "PLANNED"));

        service.invite(1L, 90L, null, "key");
        verify(txService).changeInvitationStatus(eq(pending), eq("INVITED"),
                eq(MeetingCoreConstants.DEFAULT_INVITE_REASON), eq(MeetingCoreConstants.ACTION_INVITE),
                eq(operator), eq("key"), anyString());

        MeetingAttendee declined = attendee(90L, 1L, 10L, "INTERNAL", "DECLINED", "NOT_CHECKED", "ATTENDEE");
        when(attendeeMapper.selectById(90L)).thenReturn(declined);
        MeetingAttendeeActionRequest request = new MeetingAttendeeActionRequest();
        request.setReason(" 再次邀请 ");
        service.invite(1L, 90L, request, "key");
        verify(txService).changeInvitationStatus(eq(declined), eq("INVITED"), eq("再次邀请"),
                eq(MeetingCoreConstants.ACTION_INVITE), eq(operator), eq("key"), anyString());

        when(attendeeMapper.selectById(90L)).thenReturn(
                attendee(90L, 1L, 10L, "INTERNAL", "CANCELLED", "NOT_CHECKED", "ATTENDEE"));
        assertEquals("参会人员当前邀请状态不允许邀请：CANCELLED",
                assertThrows(ServiceException.class, () -> service.invite(1L, 90L, null, "key")).getMessage());
    }

    @Test
    void respond_acceptDeclineCancelWhitelist() {
        MeetingAttendee invited = attendee(90L, 1L, 10L, "INTERNAL", "INVITED", "NOT_CHECKED", "ATTENDEE");
        when(attendeeMapper.selectById(90L)).thenReturn(invited);
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L, "PLANNED"));
        MeetingAttendeeRespondRequest accept = new MeetingAttendeeRespondRequest();
        accept.setResponse("accept");

        service.respond(1L, 90L, accept, "key");
        verify(txService).changeInvitationStatus(eq(invited), eq("ACCEPTED"),
                eq(MeetingCoreConstants.DEFAULT_ACCEPT_REASON), eq(MeetingCoreConstants.ACTION_RESPOND),
                eq(operator), eq("key"), anyString());

        MeetingAttendeeRespondRequest declineAlias = new MeetingAttendeeRespondRequest();
        declineAlias.setInvitationStatus("DECLINED");
        service.respond(1L, 90L, declineAlias, "key");
        verify(txService).changeInvitationStatus(eq(invited), eq("DECLINED"),
                eq(MeetingCoreConstants.DEFAULT_DECLINE_REASON), eq(MeetingCoreConstants.ACTION_RESPOND),
                eq(operator), eq("key"), anyString());

        MeetingAttendee pending = attendee(90L, 1L, 10L, "INTERNAL", "PENDING", "NOT_CHECKED", "ATTENDEE");
        when(attendeeMapper.selectById(90L)).thenReturn(pending);
        assertEquals("参会人员当前邀请状态不允许响应邀请：PENDING",
                assertThrows(ServiceException.class, () -> service.respond(1L, 90L, accept, "key")).getMessage());

        MeetingAttendeeRespondRequest cancel = new MeetingAttendeeRespondRequest();
        cancel.setResponse("CANCEL");
        service.respond(1L, 90L, cancel, "key");
        verify(txService).changeInvitationStatus(eq(pending), eq("CANCELLED"),
                eq(MeetingCoreConstants.DEFAULT_CANCEL_INVITE_REASON), eq(MeetingCoreConstants.ACTION_RESPOND),
                eq(operator), eq("key"), anyString());

        MeetingAttendee accepted = attendee(90L, 1L, 10L, "INTERNAL", "ACCEPTED", "NOT_CHECKED", "ATTENDEE");
        when(attendeeMapper.selectById(90L)).thenReturn(accepted);
        assertEquals("参会人员当前邀请状态不允许取消邀请：ACCEPTED",
                assertThrows(ServiceException.class, () -> service.respond(1L, 90L, cancel, "key")).getMessage());

        MeetingAttendeeRespondRequest invalid = new MeetingAttendeeRespondRequest();
        invalid.setResponse("MAYBE");
        assertEquals("响应结果不正确：MAYBE，仅支持 ACCEPT/DECLINE/CANCEL",
                assertThrows(ServiceException.class, () -> service.respond(1L, 90L, invalid, "key")).getMessage());
        assertEquals("请求体不能为空",
                assertThrows(ServiceException.class, () -> service.respond(1L, 90L, null, "key")).getMessage());
        MeetingAttendeeRespondRequest blank = new MeetingAttendeeRespondRequest();
        assertEquals("响应结果不能为空",
                assertThrows(ServiceException.class, () -> service.respond(1L, 90L, blank, "key")).getMessage());
    }

    // ------------------------------------------------------------ 出勤

    @Test
    void attendance_checkInLateLeaveAbsentTransitions() {
        MeetingAttendee notChecked = attendee(90L, 1L, 10L, "INTERNAL", "INVITED", "NOT_CHECKED", "ATTENDEE");
        when(attendeeMapper.selectById(90L)).thenReturn(notChecked);
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L, "IN_PROGRESS"));
        LocalDateTime checkInAt = LocalDateTime.of(2026, 12, 20, 9, 5);
        MeetingAttendeeAttendanceRequest checkIn = attendance("check_in");
        checkIn.setCheckInAt(checkInAt);

        service.markAttendance(1L, 90L, checkIn, "key");
        verify(txService).changeAttendanceStatus(eq(notChecked), eq("PRESENT"), eq(checkInAt), isNull(),
                eq("参会签到"), eq(operator), eq("key"), anyString());

        service.markAttendance(1L, 90L, attendance("LATE"), "key");
        verify(txService).changeAttendanceStatus(eq(notChecked), eq("LATE"), any(LocalDateTime.class), isNull(),
                eq("标记迟到"), eq(operator), eq("key"), anyString());

        service.markAttendance(1L, 90L, attendance("LEAVE"), "key");
        verify(txService).changeAttendanceStatus(eq(notChecked), eq("LEAVE"), isNull(), isNull(),
                eq("参会请假"), eq(operator), eq("key"), anyString());

        service.markAttendance(1L, 90L, attendance("ABSENT"), "key");
        verify(txService).changeAttendanceStatus(eq(notChecked), eq("ABSENT"), isNull(), isNull(),
                eq("标记缺席"), eq(operator), eq("key"), anyString());

        assertEquals("出勤动作不正确：RUN",
                assertThrows(ServiceException.class, () -> service.markAttendance(1L, 90L, attendance("RUN"),
                        "key")).getMessage());
        assertEquals("请求体不能为空",
                assertThrows(ServiceException.class, () -> service.markAttendance(1L, 90L, null, "key"))
                        .getMessage());
    }

    @Test
    void attendance_checkOutFromPresentAndLateValidatesTimes() {
        LocalDateTime checkInAt = LocalDateTime.of(2026, 12, 20, 9, 0);
        LocalDateTime checkOutAt = LocalDateTime.of(2026, 12, 20, 11, 0);
        MeetingAttendee present = attendee(90L, 1L, 10L, "INTERNAL", "ACCEPTED", "PRESENT", "ATTENDEE");
        present.setCheckInAt(checkInAt);
        when(attendeeMapper.selectById(90L)).thenReturn(present);
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L, "IN_PROGRESS"));

        MeetingAttendeeAttendanceRequest checkOut = attendance("CHECK_OUT");
        checkOut.setCheckOutAt(checkOutAt);
        service.markAttendance(1L, 90L, checkOut, "key");
        verify(txService).changeAttendanceStatus(eq(present), eq("PRESENT"), isNull(), eq(checkOutAt),
                eq("参会签退"), eq(operator), eq("key"), anyString());

        MeetingAttendee late = attendee(90L, 1L, 10L, "INTERNAL", "ACCEPTED", "LATE", "ATTENDEE");
        late.setCheckInAt(checkInAt);
        when(attendeeMapper.selectById(90L)).thenReturn(late);
        service.markAttendance(1L, 90L, checkOut, "key");
        verify(txService).changeAttendanceStatus(eq(late), eq("LATE"), isNull(), eq(checkOutAt),
                eq("参会签退"), eq(operator), eq("key"), anyString());

        assertEquals("参会人员当前出勤状态不允许签到：LATE",
                assertThrows(ServiceException.class, () -> service.markAttendance(1L, 90L, attendance("CHECK_IN"),
                        "key")).getMessage());
        assertEquals("参会人员当前出勤状态不允许标记请假或缺席：LATE",
                assertThrows(ServiceException.class, () -> service.markAttendance(1L, 90L, attendance("LEAVE"),
                        "key")).getMessage());

        MeetingAttendee notChecked = attendee(90L, 1L, 10L, "INTERNAL", "INVITED", "NOT_CHECKED", "ATTENDEE");
        when(attendeeMapper.selectById(90L)).thenReturn(notChecked);
        assertEquals("参会人员当前出勤状态不允许签退：NOT_CHECKED",
                assertThrows(ServiceException.class, () -> service.markAttendance(1L, 90L, checkOut, "key"))
                        .getMessage());

        when(attendeeMapper.selectById(90L)).thenReturn(present);
        MeetingAttendeeAttendanceRequest earlyCheckOut = attendance("CHECK_OUT");
        earlyCheckOut.setCheckOutAt(checkInAt.minusMinutes(10));
        assertEquals("签退时间不能早于签到时间",
                assertThrows(ServiceException.class, () -> service.markAttendance(1L, 90L, earlyCheckOut, "key"))
                        .getMessage());
    }

    // ------------------------------------------------------------ 查询

    @Test
    @SuppressWarnings("unchecked")
    void page_validatesMeetingAndMapsVo() {
        MeetingAttendeeQuery noMeeting = new MeetingAttendeeQuery();
        noMeeting.setCompanyId(1L);
        assertEquals("会议ID不能为空",
                assertThrows(ServiceException.class, () -> service.page(noMeeting)).getMessage());

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L, "PLANNED"));
        MeetingAttendee row = attendee(90L, 1L, 10L, "INTERNAL", "INVITED", "NOT_CHECKED", "ATTENDEE");
        row.setCreatedAt(LocalDateTime.of(2026, 12, 18, 10, 0));
        Page<MeetingAttendee> sourcePage = new Page<>(1L, 10L, 1L);
        sourcePage.setRecords(List.of(row));
        when(attendeeMapper.selectPage(any(Page.class), any())).thenReturn(sourcePage);
        MeetingAttendeeQuery query = new MeetingAttendeeQuery();
        query.setCompanyId(1L);
        query.setMeetingId(10L);
        query.setKeyword("张");

        IPage<MeetingAttendeeVO> result = service.page(query);

        assertEquals(1L, result.getTotal());
        assertEquals(1, result.getRecords().size());
        MeetingAttendeeVO vo = result.getRecords().get(0);
        assertEquals("90", vo.getId());
        assertEquals("10", vo.getMeetingId());
        assertEquals("INTERNAL", vo.getAttendeeType());
        assertEquals("5", vo.getEmployeeId());
        assertEquals("张三", vo.getAttendeeName());
        assertEquals("INVITED", vo.getInvitationStatus());
        assertEquals("NOT_CHECKED", vo.getAttendanceStatus());
        assertEquals("2026-12-18 10:00:00", vo.getCreatedAt());
    }

    @Test
    void detail_rejectsCrossCompanyAttendee() {
        when(attendeeMapper.selectById(90L)).thenReturn(
                attendee(90L, 2L, 10L, "INTERNAL", "INVITED", "NOT_CHECKED", "ATTENDEE"));
        assertEquals("参会人员不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.detail(1L, 90L)).getMessage());

        when(attendeeMapper.selectById(90L)).thenReturn(
                attendee(90L, 1L, 10L, "INTERNAL", "INVITED", "NOT_CHECKED", "ATTENDEE"));
        MeetingAttendeeVO vo = service.detail(1L, 90L);
        assertEquals("90", vo.getId());
        assertEquals("张三", vo.getAttendeeName());
    }
}
