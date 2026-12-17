package com.bory.gad.meeting.core;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.core.constants.MeetingCoreConstants;
import com.bory.gad.meeting.core.domain.MeetingInfo;
import com.bory.gad.meeting.core.mapper.MeetingInfoMapper;
import com.bory.gad.meeting.core.service.impl.MeetingInfoTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 正式会议写事务守卫：建档初始化 PLANNED/data_version=1/创建人/审计/幂等记录、
 * 编号唯一冲突翻译、更新与四类状态流转的 CAS 条件（0 行 → 409 CONFLICT）、
 * data_version 递增与状态日志落笔（NULL → PLANNED、PLANNED → READY、→ POSTPONED、→ PLANNED、→ CANCELLED）。
 */
class MeetingInfoTxServiceGuardTest extends MeetingCoreGuardTestBase {

    private static final String BIZ = MeetingCoreConstants.BIZ_MEETING;

    private MeetingInfoMapper meetingInfoMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private MeetingInfoTxService txService;

    private final LocalDateTime start = LocalDateTime.of(2026, 12, 20, 9, 0);

    private final LocalDateTime end = LocalDateTime.of(2026, 12, 20, 11, 0);

    @BeforeEach
    void setUp() {
        meetingInfoMapper = mock(MeetingInfoMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new MeetingInfoTxService(meetingInfoMapper, auditTrail, idempotencyGuard);
    }

    private MeetingInfo meeting(long companyId, String status, int dataVersion) {
        MeetingInfo meeting = new MeetingInfo();
        meeting.setId(10L);
        meeting.setCompanyId(companyId);
        meeting.setMeetingNo("GAD-MT000001");
        meeting.setStatus(status);
        meeting.setDataVersion(dataVersion);
        return meeting;
    }

    private MeetingInfo newMeeting(String remark) {
        MeetingInfo meeting = new MeetingInfo();
        meeting.setCompanyId(1L);
        meeting.setMeetingNo("GAD-MT000001");
        meeting.setMeetingSubject("经营分析会");
        meeting.setRemark(remark);
        return meeting;
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_initializesPlannedStateAuditsAndRecordsIdempotency() {
        when(meetingInfoMapper.insert(any(MeetingInfo.class))).thenAnswer(invocation -> {
            MeetingInfo inserted = invocation.getArgument(0);
            inserted.setId(10L);
            return 1;
        });

        Long id = txService.create(newMeeting("讨论Q1目标"), operator, "key", "fp");

        assertEquals(10L, id);
        ArgumentCaptor<MeetingInfo> captor = ArgumentCaptor.forClass(MeetingInfo.class);
        verify(meetingInfoMapper).insert(captor.capture());
        MeetingInfo saved = captor.getValue();
        assertEquals("PLANNED", saved.getStatus());
        assertEquals(1, saved.getDataVersion());
        assertEquals(2L, saved.getCreatedBy());
        assertEquals(2L, saved.getUpdatedBy());
        assertNotNull(saved.getCreatedAt());
        assertNotNull(saved.getUpdatedAt());
        verify(auditTrail).logStatus(1L, BIZ, 10L, StatusLog.DIM_BUSINESS, null,
                MeetingCoreConstants.MEETING_STATUS_PLANNED, MeetingCoreConstants.ACTION_CREATE,
                operator, "讨论Q1目标");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 10L, 1L, 2L);
    }

    @Test
    void create_usesDefaultReasonWhenRemarkBlank() {
        when(meetingInfoMapper.insert(any(MeetingInfo.class))).thenAnswer(invocation -> {
            MeetingInfo inserted = invocation.getArgument(0);
            inserted.setId(10L);
            return 1;
        });

        txService.create(newMeeting("  "), operator, "key", "fp");

        verify(auditTrail).logStatus(1L, BIZ, 10L, StatusLog.DIM_BUSINESS, null,
                MeetingCoreConstants.MEETING_STATUS_PLANNED, MeetingCoreConstants.ACTION_CREATE,
                operator, MeetingCoreConstants.DEFAULT_MEETING_CREATE_REASON);
    }

    @Test
    void create_translatesDuplicateMeetingNumber() {
        when(meetingInfoMapper.insert(any(MeetingInfo.class))).thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.create(newMeeting("dup"), operator, "key", "fp"));

        assertEquals("会议编号已存在", ex.getMessage());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ 编辑 / 流转

    @Test
    void update_incrementsVersionAuditsAndRecordsIdempotency() {
        MeetingInfo current = meeting(1L, "PLANNED", 1);
        MeetingInfo patch = new MeetingInfo();
        patch.setMeetingSubject("新主题");
        when(meetingInfoMapper.update(isNull(), any())).thenReturn(1);

        txService.update(current, patch, 1, operator, "key", "fp");

        verify(meetingInfoMapper).update(isNull(), any());
        verify(auditTrail).logStatus(1L, BIZ, 10L, StatusLog.DIM_BUSINESS,
                MeetingCoreConstants.MEETING_STATUS_PLANNED, MeetingCoreConstants.MEETING_STATUS_PLANNED,
                MeetingCoreConstants.ACTION_UPDATE, operator, "编辑正式会议");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 10L, 1L, 2L);
    }

    @Test
    void update_zeroRowsThrowsConflict() {
        when(meetingInfoMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.update(meeting(1L, "PLANNED", 1), new MeetingInfo(), 1, operator, "key", "fp"));

        assertEquals(409, ex.getCode().intValue());
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void markReady_logsPlannedToReadyAndConflictsOnZeroRows() {
        MeetingInfo current = meeting(1L, "PLANNED", 1);
        when(meetingInfoMapper.update(isNull(), any())).thenReturn(1);

        txService.markReady(current, 1, "准备完毕", operator, "key", "fp");

        verify(auditTrail).logStatus(1L, BIZ, 10L, StatusLog.DIM_BUSINESS,
                MeetingCoreConstants.MEETING_STATUS_PLANNED, MeetingCoreConstants.MEETING_STATUS_READY,
                MeetingCoreConstants.ACTION_READY, operator, "准备完毕");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 10L, 1L, 2L);

        when(meetingInfoMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.markReady(current, 1, "准备完毕", operator, "key2", "fp2"));
        assertEquals(409, ex.getCode().intValue());
    }

    @Test
    void postpone_setsPostponedAndAuditsReason() {
        MeetingInfo current = meeting(1L, "READY", 2);
        when(meetingInfoMapper.update(isNull(), any())).thenReturn(1);

        txService.postpone(current, 2, "主讲人出差", operator, "key", "fp");

        verify(auditTrail).logStatus(1L, BIZ, 10L, StatusLog.DIM_BUSINESS,
                MeetingCoreConstants.MEETING_STATUS_READY, MeetingCoreConstants.MEETING_STATUS_POSTPONED,
                MeetingCoreConstants.ACTION_POSTPONE, operator, "主讲人出差");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 10L, 1L, 2L);
    }

    @Test
    void reschedule_returnsToPlannedAndAudits() {
        MeetingInfo current = meeting(1L, "POSTPONED", 3);
        when(meetingInfoMapper.update(isNull(), any())).thenReturn(1);
        LocalDateTime newStart = LocalDateTime.of(2026, 12, 22, 14, 0);
        LocalDateTime newEnd = LocalDateTime.of(2026, 12, 22, 16, 0);

        txService.reschedule(current, 3, newStart, newEnd, "改到周二", operator, "key", "fp");

        verify(auditTrail).logStatus(1L, BIZ, 10L, StatusLog.DIM_BUSINESS,
                MeetingCoreConstants.MEETING_STATUS_POSTPONED, MeetingCoreConstants.MEETING_STATUS_PLANNED,
                MeetingCoreConstants.ACTION_RESCHEDULE, operator, "改到周二");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 10L, 1L, 2L);
    }

    @Test
    void cancel_setsCancelledAndAuditsReason() {
        MeetingInfo current = meeting(1L, "PLANNED", 1);
        when(meetingInfoMapper.update(isNull(), any())).thenReturn(1);

        txService.cancel(current, 1, "会务冲突", operator, "key", "fp");

        verify(auditTrail).logStatus(1L, BIZ, 10L, StatusLog.DIM_BUSINESS,
                MeetingCoreConstants.MEETING_STATUS_PLANNED, MeetingCoreConstants.MEETING_STATUS_CANCELLED,
                MeetingCoreConstants.ACTION_CANCEL, operator, "会务冲突");
        verify(idempotencyGuard).record(BIZ, "key", "fp", 10L, 1L, 2L);

        when(meetingInfoMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.cancel(current, 1, "会务冲突", operator, "key2", "fp2"));
        assertEquals(409, ex.getCode().intValue());
        verify(auditTrail, times(1)).logStatus(1L, BIZ, 10L, StatusLog.DIM_BUSINESS,
                MeetingCoreConstants.MEETING_STATUS_PLANNED, MeetingCoreConstants.MEETING_STATUS_CANCELLED,
                MeetingCoreConstants.ACTION_CANCEL, operator, "会务冲突");
        verify(idempotencyGuard, times(1)).record(any(), any(), any(), any(), any(), any());
    }
}
