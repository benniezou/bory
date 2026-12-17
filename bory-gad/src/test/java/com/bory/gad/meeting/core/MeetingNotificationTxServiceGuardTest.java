package com.bory.gad.meeting.core;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.core.constants.MeetingCoreConstants;
import com.bory.gad.meeting.core.domain.MeetingNotification;
import com.bory.gad.meeting.core.mapper.MeetingNotificationMapper;
import com.bory.gad.meeting.core.service.impl.MeetingNotificationTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 会议通知写事务守卫：新建初始化 PENDING 并同事务审计 + 幂等记录；
 * 标记已发送 / 标记失败（failure_reason）/ 取消的状态审计与幂等记录；
 * CAS 0 行翻译为 409 CONFLICT 且不落审计与幂等记录。
 */
class MeetingNotificationTxServiceGuardTest extends MeetingCoreGuardTestBase {

    private static final String BIZ = MeetingCoreConstants.BIZ_NOTIFICATION;

    private MeetingNotificationMapper notificationMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private MeetingNotificationTxService txService;

    @BeforeEach
    void setUp() {
        notificationMapper = mock(MeetingNotificationMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new MeetingNotificationTxService(notificationMapper, auditTrail, idempotencyGuard);
        when(notificationMapper.insert(any(MeetingNotification.class))).thenAnswer(invocation -> {
            MeetingNotification inserted = invocation.getArgument(0);
            inserted.setId(95L);
            return 1;
        });
        when(notificationMapper.update(isNull(), any())).thenReturn(1);
    }

    private MeetingNotification existing(String sendStatus) {
        MeetingNotification notification = new MeetingNotification();
        notification.setId(95L);
        notification.setCompanyId(1L);
        notification.setMeetingId(10L);
        notification.setAttendeeId(90L);
        notification.setRecipientType("EMPLOYEE");
        notification.setRecipientId(5L);
        notification.setRecipientName("张三");
        notification.setNotificationType("INVITATION");
        notification.setChannel("EMAIL");
        notification.setSendStatus(sendStatus);
        return notification;
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_initializesPendingAuditsAndRecordsIdempotency() {
        MeetingNotification notification = new MeetingNotification();
        notification.setCompanyId(1L);
        notification.setMeetingId(10L);
        notification.setAttendeeId(90L);
        notification.setRecipientType("EMPLOYEE");
        notification.setRecipientId(5L);
        notification.setRecipientName("张三");
        notification.setNotificationType("INVITATION");
        notification.setChannel("EMAIL");
        notification.setContentSnapshot("请于周五参会");

        Long id = txService.create(notification, operator, "key", "fp");

        assertEquals(95L, id);
        ArgumentCaptor<MeetingNotification> captor = ArgumentCaptor.forClass(MeetingNotification.class);
        verify(notificationMapper).insert(captor.capture());
        MeetingNotification saved = captor.getValue();
        assertEquals("PENDING", saved.getSendStatus());
        assertEquals(2L, saved.getCreatedBy());
        assertNotNull(saved.getCreatedAt());
        verify(auditTrail).logStatus(1L, BIZ, 95L, StatusLog.DIM_BUSINESS, null,
                MeetingCoreConstants.SEND_STATUS_PENDING, MeetingCoreConstants.ACTION_CREATE,
                operator, "新建会议通知");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 95L, 1L, 2L);
    }

    // ------------------------------------------------------------ 标记已发送

    @Test
    void markSent_updatesAndAudits() {
        txService.markSent(existing("PENDING"), "网关已受理", operator, "key", "fp");

        verify(notificationMapper).update(isNull(), any());
        verify(auditTrail).logStatus(1L, BIZ, 95L, StatusLog.DIM_BUSINESS, "PENDING",
                MeetingCoreConstants.SEND_STATUS_SENT, MeetingCoreConstants.ACTION_SEND,
                operator, "网关已受理");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 95L, 1L, 2L);
    }

    @Test
    void markSent_blankReasonFallsBackToDefault() {
        txService.markSent(existing("PENDING"), "  ", operator, "key", "fp");

        verify(auditTrail).logStatus(1L, BIZ, 95L, StatusLog.DIM_BUSINESS, "PENDING",
                MeetingCoreConstants.SEND_STATUS_SENT, MeetingCoreConstants.ACTION_SEND,
                operator, MeetingCoreConstants.DEFAULT_NOTIFICATION_SEND_REASON);
    }

    @Test
    void markSent_zeroRowsThrows409WithoutAuditOrRecord() {
        when(notificationMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.markSent(existing("PENDING"), "网关已受理", operator, "key", "fp"));

        assertEquals(409, ex.getCode().intValue());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ 标记失败

    @Test
    void markFailed_setsFailedAuditsFailureReasonAndTruncates() {
        String longReason = "失".repeat(600);
        txService.markFailed(existing("PENDING"), longReason, operator, "key", "fp");

        verify(notificationMapper).update(isNull(), any());
        verify(auditTrail).logStatus(1L, BIZ, 95L, StatusLog.DIM_BUSINESS, "PENDING",
                MeetingCoreConstants.SEND_STATUS_FAILED, MeetingCoreConstants.ACTION_FAIL,
                operator, "失".repeat(500));
        verify(idempotencyGuard).record(BIZ, "key", "fp", 95L, 1L, 2L);
    }

    @Test
    void markFailed_zeroRowsThrows409WithoutAuditOrRecord() {
        when(notificationMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.markFailed(existing("PENDING"), "邮箱不存在", operator, "key", "fp"));

        assertEquals(409, ex.getCode().intValue());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ 取消

    @Test
    void cancel_auditsAndUsesDefaultReasonWhenBlank() {
        txService.cancel(existing("PENDING"), "  ", operator, "key", "fp");

        verify(notificationMapper).update(isNull(), any());
        verify(auditTrail).logStatus(1L, BIZ, 95L, StatusLog.DIM_BUSINESS, "PENDING",
                MeetingCoreConstants.SEND_STATUS_CANCELLED, MeetingCoreConstants.ACTION_CANCEL,
                operator, MeetingCoreConstants.DEFAULT_NOTIFICATION_CANCEL_REASON);
        verify(idempotencyGuard).record(BIZ, "key", "fp", 95L, 1L, 2L);
    }

    @Test
    void cancel_zeroRowsThrows409WithoutAuditOrRecord() {
        when(notificationMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.cancel(existing("PENDING"), "会议取消", operator, "key", "fp"));

        assertEquals(409, ex.getCode().intValue());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }
}
