package com.bory.gad.meeting.core;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.core.constants.MeetingCoreConstants;
import com.bory.gad.meeting.core.domain.MeetingAttendee;
import com.bory.gad.meeting.core.domain.MeetingInfo;
import com.bory.gad.meeting.core.domain.MeetingNotification;
import com.bory.gad.meeting.core.dto.MeetingNotificationActionRequest;
import com.bory.gad.meeting.core.dto.MeetingNotificationCreateRequest;
import com.bory.gad.meeting.core.dto.MeetingNotificationQuery;
import com.bory.gad.meeting.core.mapper.MeetingAttendeeMapper;
import com.bory.gad.meeting.core.mapper.MeetingInfoMapper;
import com.bory.gad.meeting.core.mapper.MeetingNotificationMapper;
import com.bory.gad.meeting.core.service.impl.MeetingNotificationServiceImpl;
import com.bory.gad.meeting.core.service.impl.MeetingNotificationTxService;
import com.bory.gad.meeting.core.vo.MeetingNotificationVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 会议通知编排守卫：会议同公司存在、attendee_id 必须属于该会议且同公司、接收人/通知类型/渠道枚举、
 * 接收人姓名必填与内容快照长度、幂等重放、仅 PENDING 可标记已发送/失败（必填失败原因）/取消、
 * 分页查询 VO 映射。
 */
class MeetingNotificationServiceImplGuardTest extends MeetingCoreGuardTestBase {

    private MeetingNotificationTxService txService;

    private MeetingNotificationMapper notificationMapper;

    private MeetingInfoMapper meetingInfoMapper;

    private MeetingAttendeeMapper attendeeMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private MeetingNotificationServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(MeetingNotificationTxService.class);
        notificationMapper = mock(MeetingNotificationMapper.class);
        meetingInfoMapper = mock(MeetingInfoMapper.class);
        attendeeMapper = mock(MeetingAttendeeMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new MeetingNotificationServiceImpl(txService, notificationMapper, meetingInfoMapper,
                attendeeMapper, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("key")).thenReturn("key");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private MeetingInfo meeting(long companyId) {
        MeetingInfo meeting = new MeetingInfo();
        meeting.setId(10L);
        meeting.setCompanyId(companyId);
        meeting.setMeetingNo("GAD-MT000001");
        meeting.setStatus("PLANNED");
        return meeting;
    }

    private MeetingAttendee attendee(long companyId, long meetingId) {
        MeetingAttendee attendee = new MeetingAttendee();
        attendee.setId(90L);
        attendee.setCompanyId(companyId);
        attendee.setMeetingId(meetingId);
        return attendee;
    }

    private MeetingNotificationCreateRequest createRequest() {
        MeetingNotificationCreateRequest request = new MeetingNotificationCreateRequest();
        request.setCompanyId(1L);
        request.setMeetingId(10L);
        request.setAttendeeId(90L);
        request.setRecipientType("employee");
        request.setRecipientId(5L);
        request.setRecipientName(" 张三 ");
        request.setNotificationType("invitation");
        request.setChannel("email");
        request.setContentSnapshot(" 请于周五参会 ");
        return request;
    }

    private MeetingNotification notification(long id, long companyId, String sendStatus) {
        MeetingNotification notification = new MeetingNotification();
        notification.setId(id);
        notification.setCompanyId(companyId);
        notification.setMeetingId(10L);
        notification.setAttendeeId(90L);
        notification.setRecipientType("EMPLOYEE");
        notification.setRecipientId(5L);
        notification.setRecipientName("张三");
        notification.setNotificationType("INVITATION");
        notification.setChannel("EMAIL");
        notification.setSendStatus(sendStatus);
        notification.setCreatedBy(2L);
        notification.setCreatedAt(LocalDateTime.of(2026, 12, 20, 9, 0));
        return notification;
    }

    // ------------------------------------------------------------ 新增

    @Test
    void create_validatesMeetingAndAttendeeAndDelegates() {
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L));
        when(attendeeMapper.selectById(90L)).thenReturn(attendee(1L, 10L));
        when(txService.create(any(MeetingNotification.class), any(), anyString(), anyString())).thenReturn(95L);

        String result = service.create(createRequest(), "key");

        assertEquals("95", result);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<MeetingNotification> captor = ArgumentCaptor.forClass(MeetingNotification.class);
        verify(txService).create(captor.capture(), eq(operator), eq("key"), anyString());
        MeetingNotification saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(10L, saved.getMeetingId());
        assertEquals(90L, saved.getAttendeeId());
        assertEquals("EMPLOYEE", saved.getRecipientType());
        assertEquals(5L, saved.getRecipientId());
        assertEquals("张三", saved.getRecipientName());
        assertEquals("INVITATION", saved.getNotificationType());
        assertEquals("EMAIL", saved.getChannel());
        assertEquals("请于周五参会", saved.getContentSnapshot());
    }

    @Test
    void create_allowsNullAttendeeId() {
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L));
        when(txService.create(any(MeetingNotification.class), any(), anyString(), anyString())).thenReturn(96L);
        MeetingNotificationCreateRequest request = createRequest();
        request.setAttendeeId(null);
        request.setRecipientType("other");

        assertEquals("96", service.create(request, "key"));

        ArgumentCaptor<MeetingNotification> captor = ArgumentCaptor.forClass(MeetingNotification.class);
        verify(txService).create(captor.capture(), eq(operator), eq("key"), anyString());
        assertNull(captor.getValue().getAttendeeId());
        assertEquals("OTHER", captor.getValue().getRecipientType());
    }

    @Test
    void create_validatesEnumsAndRequiredFields() {
        MeetingNotificationCreateRequest badType = createRequest();
        badType.setRecipientType("ROBOT");
        assertEquals("接收人类型不正确：ROBOT",
                assertThrows(ServiceException.class, () -> service.create(badType, "key")).getMessage());

        MeetingNotificationCreateRequest noName = createRequest();
        noName.setRecipientName("  ");
        assertEquals("接收人姓名不能为空",
                assertThrows(ServiceException.class, () -> service.create(noName, "key")).getMessage());

        MeetingNotificationCreateRequest badNotificationType = createRequest();
        badNotificationType.setNotificationType("SPAM");
        assertEquals("通知类型不正确：SPAM",
                assertThrows(ServiceException.class, () -> service.create(badNotificationType, "key")).getMessage());

        MeetingNotificationCreateRequest badChannel = createRequest();
        badChannel.setChannel("FAX");
        assertEquals("通知渠道不正确：FAX",
                assertThrows(ServiceException.class, () -> service.create(badChannel, "key")).getMessage());

        MeetingNotificationCreateRequest noMeeting = createRequest();
        noMeeting.setMeetingId(null);
        assertEquals("会议ID不能为空",
                assertThrows(ServiceException.class, () -> service.create(noMeeting, "key")).getMessage());
        verify(txService, never()).create(any(), any(), anyString(), anyString());
    }

    @Test
    void create_rejectsMissingMeetingOrForeignAttendee() {
        MeetingNotificationCreateRequest request = createRequest();

        when(meetingInfoMapper.selectById(10L)).thenReturn(null);
        assertEquals("正式会议不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.create(request, "key")).getMessage());

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(2L));
        assertEquals("正式会议不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.create(request, "key")).getMessage());

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(1L));
        when(attendeeMapper.selectById(90L)).thenReturn(null);
        assertEquals("参会人员不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.create(request, "key")).getMessage());

        when(attendeeMapper.selectById(90L)).thenReturn(attendee(2L, 10L));
        assertEquals("参会人员不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.create(request, "key")).getMessage());

        when(attendeeMapper.selectById(90L)).thenReturn(attendee(1L, 11L));
        assertEquals("关联的参会人员不属于该会议",
                assertThrows(ServiceException.class, () -> service.create(request, "key")).getMessage());
        verify(txService, never()).create(any(), any(), anyString(), anyString());
    }

    @Test
    void create_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(MeetingCoreConstants.BIZ_NOTIFICATION), eq("key"), anyString()))
                .thenReturn(97L);

        assertEquals("97", service.create(createRequest(), "key"));
        verify(txService, never()).create(any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ 状态流转

    @Test
    void markSent_onlyPendingAndUsesDefaultOrCustomReason() {
        MeetingNotification pending = notification(95L, 1L, "PENDING");
        when(notificationMapper.selectById(95L)).thenReturn(pending);

        service.markSent(1L, 95L, null, "key");
        verify(txService).markSent(eq(pending), eq(MeetingCoreConstants.DEFAULT_NOTIFICATION_SEND_REASON),
                eq(operator), eq("key"), anyString());

        MeetingNotificationActionRequest request = new MeetingNotificationActionRequest();
        request.setReason(" 网关已受理 ");
        service.markSent(1L, 95L, request, "key");
        verify(txService).markSent(eq(pending), eq("网关已受理"), eq(operator), eq("key"), anyString());

        when(notificationMapper.selectById(95L)).thenReturn(notification(95L, 1L, "SENT"));
        assertEquals("会议通知当前状态不允许标记已发送：SENT",
                assertThrows(ServiceException.class, () -> service.markSent(1L, 95L, null, "key")).getMessage());
    }

    @Test
    void markFailed_requiresFailureReasonAndOnlyPending() {
        assertEquals("失败原因不能为空",
                assertThrows(ServiceException.class, () -> service.markFailed(1L, 95L, null, "key")).getMessage());

        MeetingNotificationActionRequest blank = new MeetingNotificationActionRequest();
        blank.setFailureReason("   ");
        assertEquals("失败原因不能为空",
                assertThrows(ServiceException.class, () -> service.markFailed(1L, 95L, blank, "key")).getMessage());

        MeetingNotification pending = notification(95L, 1L, "PENDING");
        when(notificationMapper.selectById(95L)).thenReturn(pending);
        MeetingNotificationActionRequest request = new MeetingNotificationActionRequest();
        request.setFailureReason(" 邮箱不存在 ");
        service.markFailed(1L, 95L, request, "key");
        verify(txService).markFailed(eq(pending), eq("邮箱不存在"), eq(operator), eq("key"), anyString());

        when(notificationMapper.selectById(95L)).thenReturn(notification(95L, 1L, "FAILED"));
        assertEquals("会议通知当前状态不允许标记失败：FAILED",
                assertThrows(ServiceException.class, () -> service.markFailed(1L, 95L, request, "key")).getMessage());
    }

    @Test
    void cancel_onlyPendingAndUsesDefaultOrCustomReason() {
        MeetingNotification pending = notification(95L, 1L, "PENDING");
        when(notificationMapper.selectById(95L)).thenReturn(pending);

        service.cancel(1L, 95L, null, "key");
        verify(txService).cancel(eq(pending), eq(MeetingCoreConstants.DEFAULT_NOTIFICATION_CANCEL_REASON),
                eq(operator), eq("key"), anyString());

        MeetingNotificationActionRequest request = new MeetingNotificationActionRequest();
        request.setChangeReason(" 会议取消 ");
        service.cancel(1L, 95L, request, "key");
        verify(txService).cancel(eq(pending), eq("会议取消"), eq(operator), eq("key"), anyString());

        when(notificationMapper.selectById(95L)).thenReturn(notification(95L, 1L, "CANCELLED"));
        assertEquals("会议通知当前状态不允许取消：CANCELLED",
                assertThrows(ServiceException.class, () -> service.cancel(1L, 95L, null, "key")).getMessage());
    }

    // ------------------------------------------------------------ 查询

    @Test
    void detail_rejectsCrossCompanyNotification() {
        when(notificationMapper.selectById(95L)).thenReturn(notification(95L, 2L, "PENDING"));
        assertEquals("会议通知不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.detail(1L, 95L)).getMessage());

        when(notificationMapper.selectById(95L)).thenReturn(notification(95L, 1L, "PENDING"));
        MeetingNotificationVO vo = service.detail(1L, 95L);
        assertEquals("95", vo.getId());
        assertEquals("张三", vo.getRecipientName());
        assertEquals("PENDING", vo.getSendStatus());
        assertNull(vo.getSentAt());
    }

    @Test
    @SuppressWarnings("unchecked")
    void page_validatesQueryAndMapsVo() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class, () -> service.page(null)).getMessage());

        MeetingNotificationQuery noCompany = new MeetingNotificationQuery();
        assertEquals("缺少公司ID",
                assertThrows(ServiceException.class, () -> service.page(noCompany)).getMessage());

        MeetingNotificationQuery badStatus = new MeetingNotificationQuery();
        badStatus.setCompanyId(1L);
        badStatus.setSendStatus("BURNED");
        assertEquals("发送状态不正确：BURNED",
                assertThrows(ServiceException.class, () -> service.page(badStatus)).getMessage());

        MeetingNotification row = notification(95L, 1L, "PENDING");
        row.setContentSnapshot("请于周五参会");
        row.setSentAt(LocalDateTime.of(2026, 12, 20, 9, 10));
        Page<MeetingNotification> sourcePage = new Page<>(1L, 10L, 1L);
        sourcePage.setRecords(List.of(row));
        when(notificationMapper.selectPage(any(Page.class), any())).thenReturn(sourcePage);
        MeetingNotificationQuery query = new MeetingNotificationQuery();
        query.setCompanyId(1L);
        query.setMeetingId(10L);
        query.setSendStatus("pending");
        query.setKeyword("张");

        IPage<MeetingNotificationVO> result = service.page(query);

        assertEquals(1L, result.getTotal());
        MeetingNotificationVO vo = result.getRecords().get(0);
        assertEquals("95", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("10", vo.getMeetingId());
        assertEquals("90", vo.getAttendeeId());
        assertEquals("EMPLOYEE", vo.getRecipientType());
        assertEquals("5", vo.getRecipientId());
        assertEquals("张三", vo.getRecipientName());
        assertEquals("INVITATION", vo.getNotificationType());
        assertEquals("EMAIL", vo.getChannel());
        assertEquals("请于周五参会", vo.getContentSnapshot());
        assertEquals("PENDING", vo.getSendStatus());
        assertEquals("2026-12-20 09:10:00", vo.getSentAt());
        assertNull(vo.getFailureReason());
        assertEquals("2", vo.getCreatedBy());
        assertEquals("2026-12-20 09:00:00", vo.getCreatedAt());
    }
}
