package com.bory.gad.meeting.booking;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.booking.constants.MeetingBookingConstants;
import com.bory.gad.meeting.booking.domain.MeetingApplication;
import com.bory.gad.meeting.booking.domain.MeetingApplicationRoom;
import com.bory.gad.meeting.booking.mapper.MeetingApplicationMapper;
import com.bory.gad.meeting.booking.mapper.MeetingApplicationRoomMapper;
import com.bory.gad.meeting.booking.service.impl.MeetingApplicationTxService;
import com.bory.gad.meeting.booking.service.impl.MeetingReviewHistoryRecorder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 会议申请写事务守卫：发号唯一键冲突翻译、申请会议室需求整单替换、状态机 CAS、
 * 审核历史追加与审计/幂等记录同事务、审核结果枚举保护。
 */
class MeetingApplicationTxServiceGuardTest extends MeetingBookingGuardTestBase {

    private static final String BIZ = MeetingBookingConstants.BIZ_APPLICATION;

    private MeetingApplicationMapper applicationMapper;

    private MeetingApplicationRoomMapper applicationRoomMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private MeetingReviewHistoryRecorder historyRecorder;

    private MeetingApplicationTxService txService;

    private final LocalDateTime start = LocalDateTime.of(2026, 12, 22, 9, 0);

    private final LocalDateTime end = LocalDateTime.of(2026, 12, 22, 11, 0);

    @BeforeEach
    void setUp() {
        applicationMapper = mock(MeetingApplicationMapper.class);
        applicationRoomMapper = mock(MeetingApplicationRoomMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        historyRecorder = mock(MeetingReviewHistoryRecorder.class);
        txService = new MeetingApplicationTxService(applicationMapper, applicationRoomMapper,
                auditTrail, idempotencyGuard, historyRecorder);
        when(applicationMapper.update(isNull(), any())).thenReturn(1);
    }

    private MeetingApplication application(Long id, String status) {
        MeetingApplication application = new MeetingApplication();
        application.setId(id);
        application.setCompanyId(1L);
        application.setApplicationNo("GAD-MA000001");
        application.setMeetingSubject("项目评审会");
        application.setMeetingType("PROJECT");
        application.setMeetingMode("OFFLINE");
        application.setOrganizerId(2L);
        application.setExpectedStartAt(start);
        application.setExpectedEndAt(end);
        application.setStatus(status);
        return application;
    }

    private MeetingApplicationRoom roomRow(Long id, Long applicationId) {
        MeetingApplicationRoom room = new MeetingApplicationRoom();
        room.setId(id);
        room.setApplicationId(applicationId);
        room.setRoomId(5L);
        room.setRequiredCapacity(10);
        room.setRequiredLayout("U_SHAPE");
        room.setStartAt(start);
        room.setEndAt(end);
        return room;
    }

    @Test
    void create_insertsApplicationAndRoomsAndRecordsIdempotency() {
        MeetingApplication application = application(null, "DRAFT");
        MeetingApplicationRoom room = roomRow(77L, 99L);
        when(applicationMapper.insert(any(MeetingApplication.class))).thenAnswer(invocation -> {
            MeetingApplication entity = invocation.getArgument(0);
            entity.setId(66L);
            return 1;
        });

        Long id = txService.create(application, List.of(room), operator, "key", "fp");

        assertEquals(66L, id);
        assertNotNull(application.getCreatedAt());
        assertNotNull(application.getUpdatedAt());
        assertNull(room.getId());
        assertEquals(66L, room.getApplicationId());
        assertNotNull(room.getCreatedAt());
        verify(applicationRoomMapper).insert(room);
        verify(auditTrail).logStatus(1L, BIZ, 66L, "BUSINESS", null, "DRAFT", "CREATE", operator, "项目评审会");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 66L, 1L, 2L);
    }

    @Test
    void create_translatesDuplicateNumberAndAllowsEmptyRooms() {
        MeetingApplication application = application(null, "DRAFT");
        when(applicationMapper.insert(any(MeetingApplication.class))).thenThrow(new DuplicateKeyException("dup"));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(application, List.of(), operator, "key", "fp"));
        assertTrue(ex.getMessage().contains("会议申请编号已存在"));
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());

        MeetingApplication ok = application(null, "DRAFT");
        when(applicationMapper.insert(any(MeetingApplication.class))).thenAnswer(invocation -> {
            MeetingApplication entity = invocation.getArgument(0);
            entity.setId(67L);
            return 1;
        });
        assertEquals(67L, txService.create(ok, null, operator, "key", "fp"));
        verify(applicationRoomMapper, never()).insert(any(MeetingApplicationRoom.class));
    }

    @Test
    void update_casAndReplacesRoomsWholesale() {
        MeetingApplication current = application(66L, "DRAFT");
        MeetingApplication patch = application(66L, "DRAFT");
        MeetingApplicationRoom fresh = roomRow(77L, 1L);

        txService.update(current, patch, List.of(fresh), operator, "key", "fp");

        verify(applicationRoomMapper).delete(any());
        verify(applicationRoomMapper).insert(fresh);
        assertNull(fresh.getId());
        assertEquals(66L, fresh.getApplicationId());
        assertNotNull(fresh.getCreatedAt());
        verify(auditTrail).logStatus(1L, BIZ, 66L, "BUSINESS", "DRAFT", "DRAFT", "UPDATE", operator, "编辑会议申请");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 66L, 1L, 2L);

        when(applicationMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.update(current, patch, List.of(fresh), operator, "key", "fp"));
        assertTrue(ex.getMessage().contains("会议申请已被他人修改或删除"));
    }

    @Test
    void submit_movesToSubmittedAndRecords() {
        MeetingApplication current = application(66L, "RETURNED");

        txService.submit(current, operator, "key", "fp");

        verify(applicationMapper).update(isNull(), any());
        verify(auditTrail).logStatus(1L, BIZ, 66L, "BUSINESS", "RETURNED", "SUBMITTED", "SUBMIT", operator,
                "提交会议申请");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 66L, 1L, 2L);

        when(applicationMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.submit(current, operator, "key", "fp"));
        assertTrue(ex.getMessage().contains("会议申请已被他人修改或删除"));
    }

    @Test
    void review_approvedRejectedReturnedAppendHistory() {
        MeetingApplication current = application(66L, "SUBMITTED");

        txService.review(current, "APPROVED", "同意", 51L, operator, "key", "fp");
        verify(auditTrail).logStatus(1L, BIZ, 66L, "BUSINESS", "SUBMITTED", "APPROVED", "REVIEW", operator, "同意");
        verify(historyRecorder).append(eq(1L), eq("APPLICATION"), eq(66L), eq("APPROVED"), eq(operator),
                eq("同意"), eq(51L), any(LocalDateTime.class));
        verify(idempotencyGuard).record(BIZ, "key", "fp", 66L, 1L, 2L);

        txService.review(current, "REJECTED", null, null, operator, "key", "fp");
        verify(auditTrail).logStatus(1L, BIZ, 66L, "BUSINESS", "SUBMITTED", "REJECTED", "REVIEW", operator,
                "审核拒绝");
        verify(historyRecorder).append(eq(1L), eq("APPLICATION"), eq(66L), eq("REJECTED"), eq(operator),
                isNull(), isNull(), any(LocalDateTime.class));

        txService.review(current, "RETURNED", "补充议程", null, operator, "key", "fp");
        verify(auditTrail).logStatus(1L, BIZ, 66L, "BUSINESS", "SUBMITTED", "RETURNED", "REVIEW", operator,
                "补充议程");
        verify(historyRecorder).append(eq(1L), eq("APPLICATION"), eq(66L), eq("RETURNED"), eq(operator),
                eq("补充议程"), isNull(), any(LocalDateTime.class));

        ServiceException invalid = assertThrows(ServiceException.class,
                () -> txService.review(current, "BAD", null, null, operator, "key", "fp"));
        assertTrue(invalid.getMessage().contains("审核结果不正确：BAD"));
    }

    @Test
    void review_casZeroRowsThrowsBeforeHistory() {
        when(applicationMapper.update(isNull(), any())).thenReturn(0);
        MeetingApplication current = application(66L, "SUBMITTED");
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.review(current, "APPROVED", "同意", null, operator, "key", "fp"));
        assertTrue(ex.getMessage().contains("会议申请已被他人修改或删除"));
        verify(historyRecorder, never()).append(any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void arrange_andCancel_updateStatusWithAudit() {
        MeetingApplication current = application(66L, "APPROVED");

        txService.arrange(current, "排期确认", operator, "key", "fp");
        verify(auditTrail).logStatus(1L, BIZ, 66L, "BUSINESS", "APPROVED", "ARRANGED", "ARRANGE", operator,
                "排期确认");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 66L, 1L, 2L);

        MeetingApplication submitted = application(67L, "SUBMITTED");
        txService.cancel(submitted, "不需要了", operator, "key", "fp");
        verify(auditTrail).logStatus(1L, BIZ, 67L, "BUSINESS", "SUBMITTED", "CANCELLED", "CANCEL", operator,
                "不需要了");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 67L, 1L, 2L);

        when(applicationMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.cancel(submitted, "不需要了", operator, "key", "fp"));
        assertTrue(ex.getMessage().contains("会议申请已被他人修改或删除"));
    }

    @Test
    void review_approvedDefaultReasonWhenCommentNull() {
        MeetingApplication current = application(66L, "SUBMITTED");
        txService.review(current, "APPROVED", null, null, operator, "key", "fp");
        verify(auditTrail).logStatus(1L, BIZ, 66L, "BUSINESS", "SUBMITTED", "APPROVED", "REVIEW", operator,
                "审核通过");
        verify(historyRecorder).append(eq(1L), eq("APPLICATION"), eq(66L), eq("APPROVED"), eq(operator),
                isNull(), isNull(), any(LocalDateTime.class));
    }
}
