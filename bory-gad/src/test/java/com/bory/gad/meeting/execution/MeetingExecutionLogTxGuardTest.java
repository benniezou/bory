package com.bory.gad.meeting.execution;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.core.domain.MeetingInfo;
import com.bory.gad.meeting.core.mapper.MeetingInfoMapper;
import com.bory.gad.meeting.execution.constants.MeetingExecutionConstants;
import com.bory.gad.meeting.execution.domain.MeetingExecutionLog;
import com.bory.gad.meeting.execution.mapper.MeetingExecutionLogMapper;
import com.bory.gad.meeting.execution.service.impl.MeetingExecutionLogTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.Collection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 会议执行日志写事务守卫：正式会议 CAS 条件（id + company_id + status + data_version）、
 * data_version 递增、日志 before/after 状态与动作、审计业务类型 GAD_MEETING、幂等键登记、0 行 → 409；
 * EXTEND 仅更新 planned_end_at 不改状态、EXCEPTION/record 不更新会议。
 */
class MeetingExecutionLogTxGuardTest extends MeetingExecutionGuardTestBase {

    private static final String BIZ_LOG = MeetingExecutionConstants.BIZ_EXECUTION_LOG;

    private static final String BIZ_MEETING = MeetingExecutionConstants.BIZ_MEETING;

    private MeetingExecutionLogMapper executionLogMapper;

    private MeetingInfoMapper meetingInfoMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private MeetingExecutionLogTxService txService;

    private final LocalDateTime nine = LocalDateTime.of(2026, 12, 20, 9, 0);

    private final LocalDateTime ten = LocalDateTime.of(2026, 12, 20, 10, 0);

    private final LocalDateTime eleven = LocalDateTime.of(2026, 12, 20, 11, 0);

    @BeforeEach
    void setUp() {
        executionLogMapper = mock(MeetingExecutionLogMapper.class);
        meetingInfoMapper = mock(MeetingInfoMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new MeetingExecutionLogTxService(executionLogMapper, meetingInfoMapper, auditTrail,
                idempotencyGuard);
        when(executionLogMapper.insert(any(MeetingExecutionLog.class))).thenAnswer(invocation -> {
            invocation.<MeetingExecutionLog>getArgument(0).setId(50L);
            return 1;
        });
        when(meetingInfoMapper.update(isNull(), any())).thenReturn(1);
    }

    private MeetingInfo meeting(String status, Integer dataVersion) {
        MeetingInfo meeting = new MeetingInfo();
        meeting.setId(10L);
        meeting.setCompanyId(1L);
        meeting.setStatus(status);
        meeting.setDataVersion(dataVersion);
        return meeting;
    }

    @SuppressWarnings("unchecked")
    private LambdaUpdateWrapper<MeetingInfo> captureMeetingUpdate() {
        ArgumentCaptor<Wrapper<MeetingInfo>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(meetingInfoMapper).update(isNull(), captor.capture());
        return (LambdaUpdateWrapper<MeetingInfo>) captor.getValue();
    }

    private MeetingExecutionLog captureInsertedLog() {
        ArgumentCaptor<MeetingExecutionLog> captor = ArgumentCaptor.forClass(MeetingExecutionLog.class);
        verify(executionLogMapper).insert(captor.capture());
        return captor.getValue();
    }

    // ------------------------------------------------------------ START

    @Test
    void start_updatesMeetingCasInsertsLogAuditsAndRecords() {
        MeetingInfo current = meeting("READY", 3);

        Long id = txService.start(current, 3, nine, nine, null, operator, "key", "fp");

        assertEquals(50L, id);
        LambdaUpdateWrapper<MeetingInfo> wrapper = captureMeetingUpdate();
        String set = wrapper.getSqlSet();
        String where = wrapper.getTargetSql();
        Collection<Object> params = wrapper.getParamNameValuePairs().values();
        assertTrue(set.contains("status"), set);
        assertTrue(set.contains("actual_start_at"), set);
        assertTrue(set.contains("data_version"), set);
        assertTrue(set.contains("updated_by"), set);
        assertTrue(set.contains("updated_at"), set);
        assertTrue(where.contains("data_version"), where);
        assertTrue(where.contains("status"), where);
        assertTrue(where.contains("company_id"), where);
        assertTrue(where.contains("id"), where);
        assertTrue(params.contains("IN_PROGRESS"));
        assertTrue(params.contains(4));
        assertTrue(params.contains(3));
        assertTrue(params.contains(2L));
        assertTrue(params.contains("READY"));
        assertTrue(params.contains(nine));

        MeetingExecutionLog log = captureInsertedLog();
        assertEquals(1L, log.getCompanyId());
        assertEquals(10L, log.getMeetingId());
        assertEquals(MeetingExecutionConstants.LOG_ACTION_START, log.getActionType());
        assertEquals(nine, log.getActionAt());
        assertEquals("READY", log.getBeforeStatus());
        assertEquals(MeetingExecutionConstants.MEETING_STATUS_IN_PROGRESS, log.getAfterStatus());
        assertEquals(2L, log.getOperatorId());
        assertEquals(MeetingExecutionConstants.DEFAULT_START_REASON, log.getReason());
        assertEquals(nine, log.getActualStartAt());
        assertNull(log.getActualEndAt());
        assertNull(log.getExtensionMinutes());
        assertNotNull(log.getCreatedAt());

        verify(auditTrail).logStatus(1L, BIZ_MEETING, 10L, StatusLog.DIM_BUSINESS,
                "READY", MeetingExecutionConstants.MEETING_STATUS_IN_PROGRESS,
                MeetingExecutionConstants.LOG_ACTION_START, operator,
                MeetingExecutionConstants.DEFAULT_START_REASON);
        verify(idempotencyGuard).record(BIZ_LOG, "key", "fp", 50L, 1L, 2L);
    }

    @Test
    void start_casConflictThrows409WithoutSideEffects() {
        when(meetingInfoMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.start(meeting("READY", 3), 3, nine, nine, null, operator, "key", "fp"));
        assertEquals("正式会议已被他人修改或删除，请刷新后重试", ex.getMessage());
        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        verify(executionLogMapper, never()).insert(any(MeetingExecutionLog.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(idempotencyGuard, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void start_truncatesLongReasonTo500InLogAndAudit() {
        String longReason = "开".repeat(600);
        txService.start(meeting("PLANNED", 1), 1, nine, nine, longReason, operator, "key", "fp");
        MeetingExecutionLog log = captureInsertedLog();
        assertEquals(MeetingExecutionConstants.STATUS_LOG_REASON_MAX_LEN, log.getReason().length());
        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ_MEETING), eq(10L), eq(StatusLog.DIM_BUSINESS),
                eq("PLANNED"), eq(MeetingExecutionConstants.MEETING_STATUS_IN_PROGRESS),
                eq(MeetingExecutionConstants.LOG_ACTION_START), eq(operator), reasonCaptor.capture());
        assertEquals(MeetingExecutionConstants.STATUS_LOG_REASON_MAX_LEN, reasonCaptor.getValue().length());
    }

    // ------------------------------------------------------------ PAUSE / RESUME

    @Test
    void pause_updatesStatusAndLogsTransition() {
        txService.pause(meeting("IN_PROGRESS", 4), 4, ten, null, operator, "key", "fp");

        LambdaUpdateWrapper<MeetingInfo> wrapper = captureMeetingUpdate();
        assertTrue(wrapper.getSqlSet().contains("status"), wrapper.getSqlSet());
        assertTrue(wrapper.getParamNameValuePairs().values().contains("PAUSED"));
        assertTrue(wrapper.getParamNameValuePairs().values().contains(5));
        MeetingExecutionLog log = captureInsertedLog();
        assertEquals(MeetingExecutionConstants.LOG_ACTION_PAUSE, log.getActionType());
        assertEquals("IN_PROGRESS", log.getBeforeStatus());
        assertEquals("PAUSED", log.getAfterStatus());
        assertEquals(MeetingExecutionConstants.DEFAULT_PAUSE_REASON, log.getReason());
        assertNull(log.getActualStartAt());
        verify(auditTrail).logStatus(1L, BIZ_MEETING, 10L, StatusLog.DIM_BUSINESS,
                "IN_PROGRESS", "PAUSED", MeetingExecutionConstants.LOG_ACTION_PAUSE, operator,
                MeetingExecutionConstants.DEFAULT_PAUSE_REASON);
        verify(idempotencyGuard).record(BIZ_LOG, "key", "fp", 50L, 1L, 2L);
    }

    @Test
    void resume_updatesStatusAndLogsTransition() {
        txService.resume(meeting("PAUSED", 5), 5, ten, "继续", operator, "key", "fp");

        LambdaUpdateWrapper<MeetingInfo> wrapper = captureMeetingUpdate();
        assertTrue(wrapper.getParamNameValuePairs().values().contains("IN_PROGRESS"));
        assertTrue(wrapper.getParamNameValuePairs().values().contains(6));
        MeetingExecutionLog log = captureInsertedLog();
        assertEquals(MeetingExecutionConstants.LOG_ACTION_RESUME, log.getActionType());
        assertEquals("PAUSED", log.getBeforeStatus());
        assertEquals("IN_PROGRESS", log.getAfterStatus());
        assertEquals("继续", log.getReason());
        verify(auditTrail).logStatus(1L, BIZ_MEETING, 10L, StatusLog.DIM_BUSINESS,
                "PAUSED", "IN_PROGRESS", MeetingExecutionConstants.LOG_ACTION_RESUME, operator, "继续");
    }

    // ------------------------------------------------------------ END

    @Test
    void end_updatesActualEndAtAndLogsCompleted() {
        txService.end(meeting("IN_PROGRESS", 5), 5, eleven, eleven, null, operator, "key", "fp");

        LambdaUpdateWrapper<MeetingInfo> wrapper = captureMeetingUpdate();
        assertTrue(wrapper.getSqlSet().contains("actual_end_at"), wrapper.getSqlSet());
        assertTrue(wrapper.getSqlSet().contains("status"), wrapper.getSqlSet());
        assertTrue(wrapper.getParamNameValuePairs().values().contains("COMPLETED"));
        assertTrue(wrapper.getParamNameValuePairs().values().contains(6));
        assertTrue(wrapper.getParamNameValuePairs().values().contains(eleven));
        MeetingExecutionLog log = captureInsertedLog();
        assertEquals(MeetingExecutionConstants.LOG_ACTION_END, log.getActionType());
        assertEquals("IN_PROGRESS", log.getBeforeStatus());
        assertEquals("COMPLETED", log.getAfterStatus());
        assertEquals(eleven, log.getActualEndAt());
        assertNull(log.getActualStartAt());
        assertEquals(MeetingExecutionConstants.DEFAULT_END_REASON, log.getReason());
        verify(auditTrail).logStatus(1L, BIZ_MEETING, 10L, StatusLog.DIM_BUSINESS,
                "IN_PROGRESS", "COMPLETED", MeetingExecutionConstants.LOG_ACTION_END, operator,
                MeetingExecutionConstants.DEFAULT_END_REASON);
    }

    // ------------------------------------------------------------ POSTPONE / CANCEL

    @Test
    void postpone_updatesReasonAndLogsPostponed() {
        txService.postpone(meeting("PLANNED", 2), 2, ten, "场地冲突", operator, "key", "fp");

        LambdaUpdateWrapper<MeetingInfo> wrapper = captureMeetingUpdate();
        assertTrue(wrapper.getSqlSet().contains("postpone_reason"), wrapper.getSqlSet());
        assertTrue(wrapper.getSqlSet().contains("status"), wrapper.getSqlSet());
        assertTrue(wrapper.getParamNameValuePairs().values().contains("POSTPONED"));
        assertTrue(wrapper.getParamNameValuePairs().values().contains("场地冲突"));
        assertTrue(wrapper.getParamNameValuePairs().values().contains(3));
        MeetingExecutionLog log = captureInsertedLog();
        assertEquals(MeetingExecutionConstants.LOG_ACTION_POSTPONE, log.getActionType());
        assertEquals("PLANNED", log.getBeforeStatus());
        assertEquals("POSTPONED", log.getAfterStatus());
        assertEquals("场地冲突", log.getReason());
        verify(auditTrail).logStatus(1L, BIZ_MEETING, 10L, StatusLog.DIM_BUSINESS,
                "PLANNED", "POSTPONED", MeetingExecutionConstants.LOG_ACTION_POSTPONE, operator, "场地冲突");
    }

    @Test
    void cancel_updatesReasonAndLogsCancelled() {
        txService.cancel(meeting("READY", 2), 2, ten, "临时取消", operator, "key", "fp");

        LambdaUpdateWrapper<MeetingInfo> wrapper = captureMeetingUpdate();
        assertTrue(wrapper.getSqlSet().contains("cancel_reason"), wrapper.getSqlSet());
        assertTrue(wrapper.getSqlSet().contains("status"), wrapper.getSqlSet());
        assertTrue(wrapper.getParamNameValuePairs().values().contains("CANCELLED"));
        assertTrue(wrapper.getParamNameValuePairs().values().contains("临时取消"));
        MeetingExecutionLog log = captureInsertedLog();
        assertEquals(MeetingExecutionConstants.LOG_ACTION_CANCEL, log.getActionType());
        assertEquals("READY", log.getBeforeStatus());
        assertEquals("CANCELLED", log.getAfterStatus());
        assertEquals("临时取消", log.getReason());
        verify(auditTrail).logStatus(1L, BIZ_MEETING, 10L, StatusLog.DIM_BUSINESS,
                "READY", "CANCELLED", MeetingExecutionConstants.LOG_ACTION_CANCEL, operator, "临时取消");
        verify(idempotencyGuard).record(BIZ_LOG, "key", "fp", 50L, 1L, 2L);
    }

    // ------------------------------------------------------------ EXTEND

    @Test
    void extend_updatesOnlyPlannedEndAtAndLogsSameStatus() {
        LocalDateTime newEnd = ten.plusMinutes(30);
        txService.extend(meeting("IN_PROGRESS", 6), 6, ten, newEnd, 30, null, operator, "key", "fp");

        LambdaUpdateWrapper<MeetingInfo> wrapper = captureMeetingUpdate();
        String set = wrapper.getSqlSet();
        String where = wrapper.getTargetSql();
        Collection<Object> params = wrapper.getParamNameValuePairs().values();
        assertTrue(set.contains("planned_end_at"), set);
        assertTrue(set.contains("data_version"), set);
        assertFalse(set.contains("status"), "延长不应修改会议状态: " + set);
        assertTrue(where.contains("data_version"), where);
        assertTrue(where.contains("status"), where);
        assertTrue(where.contains("company_id"), where);
        assertTrue(params.contains(newEnd));
        assertTrue(params.contains(7));
        assertTrue(params.contains("IN_PROGRESS"));

        MeetingExecutionLog log = captureInsertedLog();
        assertEquals(MeetingExecutionConstants.LOG_ACTION_EXTEND, log.getActionType());
        assertEquals("IN_PROGRESS", log.getBeforeStatus());
        assertEquals("IN_PROGRESS", log.getAfterStatus());
        assertEquals(30, log.getExtensionMinutes());
        assertEquals("延长会议计划结束时间", log.getReason());
        verify(auditTrail).logStatus(1L, BIZ_MEETING, 10L, StatusLog.DIM_BUSINESS,
                "IN_PROGRESS", "IN_PROGRESS", MeetingExecutionConstants.LOG_ACTION_EXTEND, operator,
                "延长会议计划结束时间");
        verify(idempotencyGuard).record(BIZ_LOG, "key", "fp", 50L, 1L, 2L);
    }

    @Test
    void extend_casConflictThrows409() {
        when(meetingInfoMapper.update(isNull(), any())).thenReturn(0);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.extend(meeting("READY", 1), 1, ten, eleven, 60, "延长", operator, "key", "fp"));
        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        verify(executionLogMapper, never()).insert(any(MeetingExecutionLog.class));
        verify(auditTrail, never()).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    // ------------------------------------------------------------ 仅登记日志

    @Test
    void recordLog_insertsLogAndAuditWithoutTouchingMeeting() {
        Long id = txService.recordLog(meeting("COMPLETED", 9), MeetingExecutionConstants.LOG_ACTION_EXCEPTION,
                ten, "投影仪故障", null, null, null, operator, "key", "fp");

        assertEquals(50L, id);
        verify(meetingInfoMapper, never()).update(any(), any());
        MeetingExecutionLog log = captureInsertedLog();
        assertEquals("COMPLETED", log.getBeforeStatus());
        assertEquals("COMPLETED", log.getAfterStatus());
        assertEquals(MeetingExecutionConstants.LOG_ACTION_EXCEPTION, log.getActionType());
        assertEquals("投影仪故障", log.getReason());
        assertEquals(2L, log.getOperatorId());
        verify(auditTrail).logStatus(1L, BIZ_MEETING, 10L, StatusLog.DIM_BUSINESS,
                "COMPLETED", "COMPLETED", MeetingExecutionConstants.LOG_ACTION_EXCEPTION, operator,
                "投影仪故障");
        verify(idempotencyGuard).record(BIZ_LOG, "key", "fp", 50L, 1L, 2L);
    }

    @Test
    void recordLog_defaultsBlankReasonToActionTypeAndKeepsTimes() {
        txService.recordLog(meeting("CANCELLED", 9), "START", ten, null, nine, eleven, 15,
                operator, "key", "fp");

        verify(meetingInfoMapper, never()).update(any(), any());
        MeetingExecutionLog log = captureInsertedLog();
        assertEquals("START", log.getReason());
        assertEquals("CANCELLED", log.getBeforeStatus());
        assertEquals("CANCELLED", log.getAfterStatus());
        assertEquals(nine, log.getActualStartAt());
        assertEquals(eleven, log.getActualEndAt());
        assertEquals(15, log.getExtensionMinutes());
        verify(auditTrail).logStatus(1L, BIZ_MEETING, 10L, StatusLog.DIM_BUSINESS,
                "CANCELLED", "CANCELLED", "START", operator, "START");
    }
}
