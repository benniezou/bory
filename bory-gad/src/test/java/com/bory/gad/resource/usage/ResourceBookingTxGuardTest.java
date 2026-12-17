package com.bory.gad.resource.usage;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.resource.usage.constants.UsageConstants;
import com.bory.gad.resource.usage.domain.ResourceBooking;
import com.bory.gad.resource.usage.mapper.ResourceBookingMapper;
import com.bory.gad.resource.usage.service.impl.ResourceBookingTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 资源共享预约写事务守卫：建单唯一键翻译与审计、草稿修改/提交/确认/驳回/取消 CAS 与审计截断、
 * 签到/签退/爽约审计及幂等键落库，任意 CAS 失败回滚不落审计与幂等键。
 */
class ResourceBookingTxGuardTest extends ResourceUsageGuardTestBase {

    private static final String BIZ = UsageConstants.BIZ_BOOKING;

    private ResourceBookingMapper bookingMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private ResourceBookingTxService txService;

    @BeforeEach
    void setUp() {
        bookingMapper = mock(ResourceBookingMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new ResourceBookingTxService(bookingMapper, auditTrail, idempotencyGuard);
    }

    private ResourceBooking booking(long id, long companyId, String status) {
        ResourceBooking booking = new ResourceBooking();
        booking.setId(id);
        booking.setCompanyId(companyId);
        booking.setBookingNo("GAD-RB-000001");
        booking.setResourceId(10L);
        booking.setApplicantId(5L);
        booking.setBookingPurpose("会议室使用");
        booking.setStatus(status);
        return booking;
    }

    // ------------------------------------------------------------ create

    @Test
    void create_persistsBookingAuditAndIdempotency() {
        ResourceBooking booking = booking(0L, 1L, null);
        booking.setId(null);
        doAnswer(invocation -> {
            invocation.<ResourceBooking>getArgument(0).setId(300L);
            return 1;
        }).when(bookingMapper).insert(any(ResourceBooking.class));

        Long result = txService.create(booking, operator, "k", "fp");

        assertEquals(300L, result);
        verify(bookingMapper).insert(booking);
        assertEquals(UsageConstants.BOOKING_STATUS_DRAFT, booking.getStatus());
        assertEquals(2L, booking.getApplicantId());
        assertNotNull(booking.getCreatedAt());
        assertNotNull(booking.getUpdatedAt());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS), isNull(),
                eq(UsageConstants.BOOKING_STATUS_DRAFT), eq(UsageConstants.ACTION_CREATE),
                eq(operator), eq("会议室使用"));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void create_translatesDuplicateKeyException() {
        when(bookingMapper.insert(any(ResourceBooking.class))).thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(booking(0L, 1L, null), operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("预约单号已存在"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ update

    @Test
    void update_rejectsStaleRow() {
        ResourceBooking current = booking(300L, 1L, UsageConstants.BOOKING_STATUS_DRAFT);
        ResourceBooking patch = booking(300L, 1L, UsageConstants.BOOKING_STATUS_DRAFT);
        when(bookingMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.update(current, patch, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源共享预约已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_persistsPatchAndAudits() {
        ResourceBooking current = booking(300L, 1L, UsageConstants.BOOKING_STATUS_DRAFT);
        ResourceBooking patch = booking(300L, 1L, UsageConstants.BOOKING_STATUS_DRAFT);
        patch.setBookingPurpose("新用途");
        when(bookingMapper.update(any(), any())).thenReturn(1);

        txService.update(current, patch, operator, "k", "fp");

        verify(bookingMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.BOOKING_STATUS_DRAFT), eq(UsageConstants.BOOKING_STATUS_DRAFT),
                eq(UsageConstants.ACTION_UPDATE), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ submit / confirm

    @Test
    void submit_rejectsStaleRow() {
        ResourceBooking current = booking(300L, 1L, UsageConstants.BOOKING_STATUS_DRAFT);
        when(bookingMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.submit(current, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源共享预约已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void submit_persistsAuditAndIdempotency() {
        ResourceBooking current = booking(300L, 1L, UsageConstants.BOOKING_STATUS_DRAFT);
        when(bookingMapper.update(any(), any())).thenReturn(1);

        txService.submit(current, operator, "k", "fp");

        verify(bookingMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.BOOKING_STATUS_DRAFT), eq(UsageConstants.BOOKING_STATUS_SUBMITTED),
                eq(UsageConstants.ACTION_SUBMIT), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void confirm_persistsAuditAndIdempotency() {
        ResourceBooking current = booking(300L, 1L, UsageConstants.BOOKING_STATUS_SUBMITTED);
        when(bookingMapper.update(any(), any())).thenReturn(1);

        txService.confirm(current, operator, "k", "fp");

        verify(bookingMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.BOOKING_STATUS_SUBMITTED), eq(UsageConstants.BOOKING_STATUS_CONFIRMED),
                eq(UsageConstants.ACTION_CONFIRM), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ reject

    @Test
    void reject_persistsStatusLogAndReview() {
        ResourceBooking current = booking(300L, 1L, UsageConstants.BOOKING_STATUS_SUBMITTED);
        when(bookingMapper.update(any(), any())).thenReturn(1);

        txService.reject(current, "资料不全", operator, "k", "fp");

        verify(bookingMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.BOOKING_STATUS_SUBMITTED), eq(UsageConstants.BOOKING_STATUS_REJECTED),
                eq(UsageConstants.ACTION_REJECT), eq(operator), eq("资料不全"));
        verify(auditTrail).logReview(eq(1L), eq(BIZ), eq(300L), eq("GAD-RB-000001"),
                eq(UsageConstants.ACTION_REJECT),
                eq(UsageConstants.BOOKING_STATUS_SUBMITTED), eq(UsageConstants.BOOKING_STATUS_REJECTED),
                eq(operator), eq("资料不全"), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void reject_rejectsStaleRow() {
        ResourceBooking current = booking(300L, 1L, UsageConstants.BOOKING_STATUS_SUBMITTED);
        when(bookingMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.reject(current, "资料不全", operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源共享预约已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(auditTrail, never()).logReview(any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void reject_truncatesOverlongReason() {
        ResourceBooking current = booking(300L, 1L, UsageConstants.BOOKING_STATUS_SUBMITTED);
        String longReason = "驳回原因".repeat(200);
        when(bookingMapper.update(any(), any())).thenReturn(1);

        txService.reject(current, longReason, operator, "k", "fp");

        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.BOOKING_STATUS_SUBMITTED), eq(UsageConstants.BOOKING_STATUS_REJECTED),
                eq(UsageConstants.ACTION_REJECT), eq(operator), reasonCaptor.capture());
        assertEquals(UsageConstants.AUDIT_REASON_MAX_LEN, reasonCaptor.getValue().length());
        verify(auditTrail).logReview(eq(1L), eq(BIZ), eq(300L), eq("GAD-RB-000001"),
                eq(UsageConstants.ACTION_REJECT),
                eq(UsageConstants.BOOKING_STATUS_SUBMITTED), eq(UsageConstants.BOOKING_STATUS_REJECTED),
                eq(operator), eq(reasonCaptor.getValue()), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    // ------------------------------------------------------------ checkin / checkout / noshow

    @Test
    void checkin_persistsAuditAndIdempotency() {
        ResourceBooking current = booking(300L, 1L, UsageConstants.BOOKING_STATUS_CONFIRMED);
        when(bookingMapper.update(any(), any())).thenReturn(1);

        txService.checkin(current, operator, "k", "fp");

        verify(bookingMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.BOOKING_STATUS_CONFIRMED), eq(UsageConstants.BOOKING_STATUS_IN_USE),
                eq(UsageConstants.ACTION_CHECKIN), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void checkout_persistsAuditAndIdempotency() {
        ResourceBooking current = booking(300L, 1L, UsageConstants.BOOKING_STATUS_IN_USE);
        when(bookingMapper.update(any(), any())).thenReturn(1);

        txService.checkout(current, operator, "k", "fp");

        verify(bookingMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.BOOKING_STATUS_IN_USE), eq(UsageConstants.BOOKING_STATUS_COMPLETED),
                eq(UsageConstants.ACTION_CHECKOUT), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void noshow_persistsAuditAndIdempotency() {
        ResourceBooking current = booking(300L, 1L, UsageConstants.BOOKING_STATUS_CONFIRMED);
        when(bookingMapper.update(any(), any())).thenReturn(1);

        txService.noshow(current, operator, "k", "fp");

        verify(bookingMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.BOOKING_STATUS_CONFIRMED), eq(UsageConstants.BOOKING_STATUS_NO_SHOW),
                eq(UsageConstants.ACTION_NOSHOW), eq(operator), isNull());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void noshow_rejectsStaleRow() {
        ResourceBooking current = booking(300L, 1L, UsageConstants.BOOKING_STATUS_CONFIRMED);
        when(bookingMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.noshow(current, operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源共享预约已被他人修改或删除"));
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ cancel

    @Test
    void cancel_persistsCancelReasonAndAudit() {
        ResourceBooking current = booking(300L, 1L, UsageConstants.BOOKING_STATUS_CONFIRMED);
        when(bookingMapper.update(any(), any())).thenReturn(1);

        txService.cancel(current, "计划变更", operator, "k", "fp");

        verify(bookingMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.BOOKING_STATUS_CONFIRMED), eq(UsageConstants.BOOKING_STATUS_CANCELLED),
                eq(UsageConstants.ACTION_CANCEL), eq(operator), eq("计划变更"));
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }

    @Test
    void cancel_rejectsStaleRow() {
        ResourceBooking current = booking(300L, 1L, UsageConstants.BOOKING_STATUS_DRAFT);
        when(bookingMapper.update(any(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.cancel(current, "计划变更", operator, "k", "fp"));

        assertTrue(ex.getMessage().contains("GAD资源共享预约已被他人修改或删除"));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void cancel_truncatesOverlongReason() {
        ResourceBooking current = booking(300L, 1L, UsageConstants.BOOKING_STATUS_DRAFT);
        String longReason = "取消原因".repeat(200);
        when(bookingMapper.update(any(), any())).thenReturn(1);

        txService.cancel(current, longReason, operator, "k", "fp");

        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(300L), eq(StatusLog.DIM_BUSINESS),
                eq(UsageConstants.BOOKING_STATUS_DRAFT), eq(UsageConstants.BOOKING_STATUS_CANCELLED),
                eq(UsageConstants.ACTION_CANCEL), eq(operator), reasonCaptor.capture());
        assertEquals(UsageConstants.AUDIT_REASON_MAX_LEN, reasonCaptor.getValue().length());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), eq("fp"), eq(300L), eq(1L), eq(2L));
    }
}
