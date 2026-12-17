package com.bory.gad.meeting.execution;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.core.domain.MeetingInfo;
import com.bory.gad.meeting.core.mapper.MeetingInfoMapper;
import com.bory.gad.meeting.execution.constants.MeetingExecutionConstants;
import com.bory.gad.meeting.execution.domain.MeetingExecutionLog;
import com.bory.gad.meeting.execution.dto.MeetingExecutionActionRequest;
import com.bory.gad.meeting.execution.dto.MeetingExecutionLogQuery;
import com.bory.gad.meeting.execution.mapper.MeetingExecutionLogMapper;
import com.bory.gad.meeting.execution.service.impl.MeetingExecutionLogServiceImpl;
import com.bory.gad.meeting.execution.service.impl.MeetingExecutionLogTxService;
import com.bory.gad.meeting.execution.vo.MeetingExecutionLogVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 会议执行日志与正式会议动作编排守卫：动作来源状态白名单、终态禁止执行动作（EXCEPTION/record 例外）、
 * 延期/取消必填原因、延长分钟数及新结束时间晚于开始时间、实际结束不得早于实际开始、
 * dataVersion 为空按 1 处理、幂等重放跳过查询与事务，以及查询/详情公司隔离与 VO 映射。
 */
class MeetingExecutionLogGuardTest extends MeetingExecutionGuardTestBase {

    private static final String BIZ = MeetingExecutionConstants.BIZ_EXECUTION_LOG;

    private MeetingExecutionLogTxService txService;

    private MeetingExecutionLogMapper executionLogMapper;

    private MeetingInfoMapper meetingInfoMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private MeetingExecutionLogServiceImpl service;

    private final LocalDateTime nine = LocalDateTime.of(2026, 12, 20, 9, 0);

    private final LocalDateTime ten = LocalDateTime.of(2026, 12, 20, 10, 0);

    private final LocalDateTime eleven = LocalDateTime.of(2026, 12, 20, 11, 0);

    @BeforeEach
    void setUp() {
        txService = mock(MeetingExecutionLogTxService.class);
        executionLogMapper = mock(MeetingExecutionLogMapper.class);
        meetingInfoMapper = mock(MeetingInfoMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new MeetingExecutionLogServiceImpl(txService, executionLogMapper, meetingInfoMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("key")).thenReturn("key");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private MeetingInfo meeting(long id, long companyId, String status, Integer dataVersion) {
        MeetingInfo meeting = new MeetingInfo();
        meeting.setId(id);
        meeting.setCompanyId(companyId);
        meeting.setStatus(status);
        meeting.setDataVersion(dataVersion);
        return meeting;
    }

    private MeetingExecutionActionRequest req(LocalDateTime actionAt) {
        MeetingExecutionActionRequest request = new MeetingExecutionActionRequest();
        request.setActionAt(actionAt);
        return request;
    }

    // ------------------------------------------------------------ START

    @Test
    void start_defaultsActualStartAtToActionAtAndDelegatesWithVersion() {
        MeetingInfo current = meeting(10L, 1L, "READY", 3);
        when(meetingInfoMapper.selectById(10L)).thenReturn(current);
        when(txService.start(eq(current), eq(3), eq(nine), eq(nine), eq("准时开始"), eq(operator), eq("key"),
                anyString())).thenReturn(50L);
        MeetingExecutionActionRequest request = req(nine);
        request.setReason("  准时开始  ");

        String result = service.start(1L, 10L, request, "key");

        assertEquals("50", result);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(txService).start(eq(current), eq(3), eq(nine), eq(nine), eq("准时开始"), eq(operator),
                eq("key"), anyString());

        MeetingInfo unbiased = meeting(11L, 1L, "PLANNED", null);
        when(meetingInfoMapper.selectById(11L)).thenReturn(unbiased);
        when(txService.start(eq(unbiased), eq(1), any(LocalDateTime.class), any(LocalDateTime.class),
                isNull(), eq(operator), eq("key"), anyString())).thenReturn(51L);
        MeetingExecutionActionRequest companyOnly = new MeetingExecutionActionRequest();
        companyOnly.setCompanyId(1L);
        assertEquals("51", service.start(null, 11L, companyOnly, "key"));
        verify(txService).start(eq(unbiased), eq(1), any(LocalDateTime.class), any(LocalDateTime.class),
                isNull(), eq(operator), eq("key"), anyString());
    }

    @Test
    void start_rejectsTerminalWrongStatusMissingMeetingAndWrongCompany() {
        MeetingExecutionActionRequest request = req(nine);
        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 1L, "COMPLETED", 1));
        assertEquals("正式会议已结束或已取消，不允许开始会议",
                assertThrows(ServiceException.class, () -> service.start(1L, 10L, request, "key")).getMessage());

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 1L, "IN_PROGRESS", 1));
        assertEquals("正式会议当前状态不允许开始会议：IN_PROGRESS",
                assertThrows(ServiceException.class, () -> service.start(1L, 10L, request, "key")).getMessage());

        when(meetingInfoMapper.selectById(10L)).thenReturn(null);
        assertEquals("正式会议不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.start(1L, 10L, request, "key")).getMessage());

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 2L, "READY", 1));
        assertEquals("正式会议不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.start(1L, 10L, request, "key")).getMessage());

        assertEquals("缺少公司ID",
                assertThrows(ServiceException.class, () -> service.start(null, 10L, request, "key")).getMessage());
        assertEquals("正式会议ID不能为空",
                assertThrows(ServiceException.class, () -> service.start(1L, null, request, "key")).getMessage());
        verify(txService, never()).start(any(), anyInt(), any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void start_replayReturnsRecordedIdWithoutLookupOrTx() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("key"), anyString())).thenReturn(50L);
        assertEquals("50", service.start(1L, 10L, req(nine), "key"));
        verify(meetingInfoMapper, never()).selectById(any());
        verify(txService, never()).start(any(), anyInt(), any(), any(), any(), any(), anyString(), anyString());
    }

    // ------------------------------------------------------------ PAUSE / RESUME

    @Test
    void pause_validatesWhitelistTerminalAndDelegates() {
        MeetingInfo current = meeting(10L, 1L, "IN_PROGRESS", 2);
        when(meetingInfoMapper.selectById(10L)).thenReturn(current);
        when(txService.pause(eq(current), eq(2), eq(ten), eq("中场休息"), eq(operator), eq("key"),
                anyString())).thenReturn(52L);
        MeetingExecutionActionRequest request = req(ten);
        request.setReason(" 中场休息 ");

        assertEquals("52", service.pause(1L, 10L, request, "key"));
        verify(txService).pause(eq(current), eq(2), eq(ten), eq("中场休息"), eq(operator), eq("key"),
                anyString());

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 1L, "READY", 2));
        assertEquals("正式会议当前状态不允许暂停会议：READY",
                assertThrows(ServiceException.class, () -> service.pause(1L, 10L, req(ten), "key")).getMessage());

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 1L, "CANCELLED", 2));
        assertEquals("正式会议已结束或已取消，不允许暂停会议",
                assertThrows(ServiceException.class, () -> service.pause(1L, 10L, req(ten), "key")).getMessage());
    }

    @Test
    void resume_validatesWhitelistAndDelegates() {
        MeetingInfo current = meeting(10L, 1L, "PAUSED", 4);
        when(meetingInfoMapper.selectById(10L)).thenReturn(current);
        when(txService.resume(eq(current), eq(4), eq(ten), isNull(), eq(operator), eq("key"), anyString()))
                .thenReturn(53L);

        assertEquals("53", service.resume(1L, 10L, req(ten), "key"));
        verify(txService).resume(eq(current), eq(4), eq(ten), isNull(), eq(operator), eq("key"), anyString());

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 1L, "IN_PROGRESS", 4));
        assertEquals("正式会议当前状态不允许恢复会议：IN_PROGRESS",
                assertThrows(ServiceException.class, () -> service.resume(1L, 10L, req(ten), "key")).getMessage());
    }

    // ------------------------------------------------------------ END

    @Test
    void end_defaultsActualEndAtValidatesOrderAndDelegates() {
        MeetingInfo current = meeting(10L, 1L, "IN_PROGRESS", 5);
        current.setActualStartAt(nine);
        when(meetingInfoMapper.selectById(10L)).thenReturn(current);
        when(txService.end(eq(current), eq(5), eq(eleven), eq(eleven), isNull(), eq(operator), eq("key"),
                anyString())).thenReturn(54L);

        assertEquals("54", service.end(1L, 10L, req(eleven), "key"));
        verify(txService).end(eq(current), eq(5), eq(eleven), eq(eleven), isNull(), eq(operator), eq("key"),
                anyString());

        MeetingExecutionActionRequest tooEarly = req(eleven);
        tooEarly.setActualEndAt(nine.minusMinutes(1));
        assertEquals("实际结束时间不能早于实际开始时间",
                assertThrows(ServiceException.class, () -> service.end(1L, 10L, tooEarly, "key")).getMessage());

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 1L, "READY", 5));
        assertEquals("正式会议当前状态不允许结束会议：READY",
                assertThrows(ServiceException.class, () -> service.end(1L, 10L, req(eleven), "key")).getMessage());

        MeetingInfo paused = meeting(10L, 1L, "PAUSED", 5);
        when(meetingInfoMapper.selectById(10L)).thenReturn(paused);
        when(txService.end(eq(paused), eq(5), eq(eleven), eq(ten), isNull(), eq(operator), eq("key"),
                anyString())).thenReturn(55L);
        MeetingExecutionActionRequest withEnd = req(eleven);
        withEnd.setActualEndAt(ten);
        assertEquals("55", service.end(1L, 10L, withEnd, "key"));
    }

    // ------------------------------------------------------------ POSTPONE / CANCEL

    @Test
    void postpone_requiresReasonAndAllowsOnlyPlannedOrReady() {
        MeetingExecutionActionRequest missing = req(ten);
        assertEquals("延期原因不能为空",
                assertThrows(ServiceException.class, () -> service.postpone(1L, 10L, missing, "key")).getMessage());

        MeetingExecutionActionRequest tooLong = req(ten);
        tooLong.setReason("延".repeat(1001));
        assertEquals("延期原因超长，最多 1000 字符",
                assertThrows(ServiceException.class, () -> service.postpone(1L, 10L, tooLong, "key")).getMessage());

        MeetingInfo current = meeting(10L, 1L, "PLANNED", 1);
        when(meetingInfoMapper.selectById(10L)).thenReturn(current);
        when(txService.postpone(eq(current), eq(1), eq(ten), eq("场地冲突"), eq(operator), eq("key"),
                anyString())).thenReturn(56L);
        MeetingExecutionActionRequest request = req(ten);
        request.setReason(" 场地冲突 ");
        assertEquals("56", service.postpone(1L, 10L, request, "key"));

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 1L, "POSTPONED", 1));
        assertEquals("正式会议当前状态不允许延期会议：POSTPONED",
                assertThrows(ServiceException.class, () -> service.postpone(1L, 10L, request, "key")).getMessage());

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 1L, "COMPLETED", 1));
        assertEquals("正式会议已结束或已取消，不允许延期会议",
                assertThrows(ServiceException.class, () -> service.postpone(1L, 10L, request, "key")).getMessage());
    }

    @Test
    void cancel_requiresReasonAndAllowsNonTerminalStatuses() {
        MeetingExecutionActionRequest missing = req(ten);
        assertEquals("取消原因不能为空",
                assertThrows(ServiceException.class, () -> service.cancel(1L, 10L, missing, "key")).getMessage());

        MeetingInfo current = meeting(10L, 1L, "POSTPONED", 6);
        when(meetingInfoMapper.selectById(10L)).thenReturn(current);
        when(txService.cancel(eq(current), eq(6), eq(ten), eq("临时取消"), eq(operator), eq("key"), anyString()))
                .thenReturn(57L);
        MeetingExecutionActionRequest request = req(ten);
        request.setReason("临时取消");
        assertEquals("57", service.cancel(1L, 10L, request, "key"));

        MeetingInfo ready = meeting(10L, 1L, "READY", 6);
        when(meetingInfoMapper.selectById(10L)).thenReturn(ready);
        when(txService.cancel(eq(ready), eq(6), eq(ten), eq("临时取消"), eq(operator), eq("key"), anyString()))
                .thenReturn(58L);
        assertEquals("58", service.cancel(1L, 10L, request, "key"));

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 1L, "COMPLETED", 6));
        assertEquals("正式会议已结束或已取消，不允许取消会议",
                assertThrows(ServiceException.class, () -> service.cancel(1L, 10L, request, "key")).getMessage());
    }

    // ------------------------------------------------------------ EXTEND

    @Test
    void extend_requiresPositiveMinutesAndComputesNewPlannedEndAt() {
        MeetingExecutionActionRequest missing = req(ten);
        assertEquals("延长分钟数必须大于 0",
                assertThrows(ServiceException.class, () -> service.extend(1L, 10L, missing, "key")).getMessage());
        MeetingExecutionActionRequest zero = req(ten);
        zero.setExtensionMinutes(0);
        assertEquals("延长分钟数必须大于 0",
                assertThrows(ServiceException.class, () -> service.extend(1L, 10L, zero, "key")).getMessage());

        MeetingInfo current = meeting(10L, 1L, "IN_PROGRESS", 7);
        current.setPlannedStartAt(nine);
        current.setPlannedEndAt(ten);
        when(meetingInfoMapper.selectById(10L)).thenReturn(current);
        when(txService.extend(eq(current), eq(7), eq(eleven), eq(ten.plusMinutes(30)), eq(30), eq("延时"),
                eq(operator), eq("key"), anyString())).thenReturn(59L);
        MeetingExecutionActionRequest request = req(eleven);
        request.setExtensionMinutes(30);
        request.setReason(" 延时 ");

        assertEquals("59", service.extend(1L, 10L, request, "key"));
        verify(txService).extend(eq(current), eq(7), eq(eleven), eq(ten.plusMinutes(30)), eq(30), eq("延时"),
                eq(operator), eq("key"), anyString());
    }

    @Test
    void extend_fallsBackToActionAtAndRejectsEndNotAfterStart() {
        MeetingInfo noPlannedEnd = meeting(10L, 1L, "READY", 1);
        when(meetingInfoMapper.selectById(10L)).thenReturn(noPlannedEnd);
        when(txService.extend(eq(noPlannedEnd), eq(1), eq(ten), eq(ten.plusMinutes(15)), eq(15), isNull(),
                eq(operator), eq("key"), anyString())).thenReturn(60L);
        MeetingExecutionActionRequest request = req(ten);
        request.setExtensionMinutes(15);
        assertEquals("60", service.extend(1L, 10L, request, "key"));

        MeetingInfo tooShort = meeting(10L, 1L, "READY", 1);
        tooShort.setPlannedStartAt(nine);
        tooShort.setPlannedEndAt(nine.minusMinutes(20));
        when(meetingInfoMapper.selectById(10L)).thenReturn(tooShort);
        assertEquals("延期后的计划结束时间必须晚于会议开始时间",
                assertThrows(ServiceException.class, () -> service.extend(1L, 10L, request, "key")).getMessage());

        MeetingInfo tooShortActual = meeting(10L, 1L, "IN_PROGRESS", 1);
        tooShortActual.setActualStartAt(ten.plusMinutes(5));
        tooShortActual.setPlannedEndAt(ten);
        when(meetingInfoMapper.selectById(10L)).thenReturn(tooShortActual);
        MeetingExecutionActionRequest late = req(ten);
        late.setExtensionMinutes(1);
        assertEquals("延期后的计划结束时间必须晚于会议开始时间",
                assertThrows(ServiceException.class, () -> service.extend(1L, 10L, late, "key")).getMessage());

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 1L, "COMPLETED", 1));
        assertEquals("正式会议已结束或已取消，不允许延长会议",
                assertThrows(ServiceException.class, () -> service.extend(1L, 10L, request, "key")).getMessage());

        when(meetingInfoMapper.selectById(10L)).thenReturn(meeting(10L, 1L, "POSTPONED", 1));
        assertEquals("正式会议当前状态不允许延长会议：POSTPONED",
                assertThrows(ServiceException.class, () -> service.extend(1L, 10L, request, "key")).getMessage());
    }

    // ------------------------------------------------------------ EXCEPTION / RECORD

    @Test
    void recordException_requiresReasonAndAllowedOnTerminalMeeting() {
        MeetingExecutionActionRequest missing = req(ten);
        assertEquals("异常说明不能为空",
                assertThrows(ServiceException.class, () -> service.recordException(1L, 10L, missing, "key"))
                        .getMessage());

        MeetingInfo terminal = meeting(10L, 1L, "COMPLETED", 9);
        when(meetingInfoMapper.selectById(10L)).thenReturn(terminal);
        when(txService.recordLog(eq(terminal), eq(MeetingExecutionConstants.LOG_ACTION_EXCEPTION), eq(ten),
                eq("投影仪故障"), isNull(), isNull(), isNull(), eq(operator), eq("key"), anyString()))
                .thenReturn(61L);
        MeetingExecutionActionRequest request = req(ten);
        request.setReason(" 投影仪故障 ");

        assertEquals("61", service.recordException(1L, 10L, request, "key"));
        verify(txService).recordLog(eq(terminal), eq(MeetingExecutionConstants.LOG_ACTION_EXCEPTION),
                eq(ten), eq("投影仪故障"), isNull(), isNull(), isNull(), eq(operator), eq("key"), anyString());

        when(meetingInfoMapper.selectById(10L)).thenReturn(null);
        assertEquals("正式会议不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.recordException(1L, 10L, request, "key"))
                        .getMessage());
    }

    @Test
    void record_validatesFieldsAndDelegatesEvenOnTerminalMeeting() {
        assertEquals("请求体不能为空",
                assertThrows(ServiceException.class, () -> service.record(1L, 10L, null, "key")).getMessage());

        MeetingExecutionActionRequest missingType = req(ten);
        missingType.setReason("原因");
        assertEquals("动作类型不能为空",
                assertThrows(ServiceException.class, () -> service.record(1L, 10L, missingType, "key")).getMessage());

        MeetingExecutionActionRequest badType = req(ten);
        badType.setActionType("BAD");
        badType.setReason("原因");
        assertEquals("动作类型不正确：BAD",
                assertThrows(ServiceException.class, () -> service.record(1L, 10L, badType, "key")).getMessage());

        MeetingExecutionActionRequest missingReason = req(ten);
        missingReason.setActionType("start");
        assertEquals("记录原因不能为空",
                assertThrows(ServiceException.class, () -> service.record(1L, 10L, missingReason, "key"))
                        .getMessage());

        MeetingExecutionActionRequest badExtension = req(ten);
        badExtension.setActionType("start");
        badExtension.setReason("原因");
        badExtension.setExtensionMinutes(0);
        assertEquals("延长分钟数必须大于 0",
                assertThrows(ServiceException.class, () -> service.record(1L, 10L, badExtension, "key"))
                        .getMessage());

        MeetingInfo terminal = meeting(10L, 1L, "CANCELLED", 9);
        when(meetingInfoMapper.selectById(10L)).thenReturn(terminal);
        when(txService.recordLog(eq(terminal), eq("START"), eq(ten), eq("补录开始"), eq(nine), eq(eleven),
                eq(15), eq(operator), eq("key"), anyString())).thenReturn(62L);
        MeetingExecutionActionRequest request = req(ten);
        request.setActionType("start");
        request.setReason(" 补录开始 ");
        request.setActualStartAt(nine);
        request.setActualEndAt(eleven);
        request.setExtensionMinutes(15);

        assertEquals("62", service.record(1L, 10L, request, "key"));
        verify(txService).recordLog(eq(terminal), eq("START"), eq(ten), eq("补录开始"), eq(nine), eq(eleven),
                eq(15), eq(operator), eq("key"), anyString());
    }

    @Test
    void record_replayReturnsRecordedIdWithoutLookup() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("key"), anyString())).thenReturn(62L);
        MeetingExecutionActionRequest request = req(ten);
        request.setActionType("exception");
        request.setReason("异常");
        assertEquals("62", service.record(1L, 10L, request, "key"));
        verify(meetingInfoMapper, never()).selectById(any());
        verify(txService, never()).recordLog(any(), anyString(), any(), anyString(), any(), any(), any(), any(),
                anyString(), anyString());
    }

    // ------------------------------------------------------------ 查询

    @Test
    void page_validatesAndMapsVo() {
        assertEquals("查询条件不能为空",
                assertThrows(ServiceException.class, () -> service.page(null)).getMessage());
        MeetingExecutionLogQuery missingCompany = new MeetingExecutionLogQuery();
        assertEquals("缺少公司ID",
                assertThrows(ServiceException.class, () -> service.page(missingCompany)).getMessage());
        MeetingExecutionLogQuery badAction = new MeetingExecutionLogQuery();
        badAction.setCompanyId(1L);
        badAction.setActionType("BAD");
        assertEquals("动作类型不正确：BAD",
                assertThrows(ServiceException.class, () -> service.page(badAction)).getMessage());

        MeetingExecutionLogQuery query = new MeetingExecutionLogQuery();
        query.setCompanyId(1L);
        query.setMeetingId(10L);
        query.setOperatorId(2L);
        query.setActionType("start");
        Page<MeetingExecutionLog> source = new Page<>(1, 10);
        MeetingExecutionLog log = new MeetingExecutionLog();
        log.setId(70L);
        log.setCompanyId(1L);
        log.setMeetingId(10L);
        log.setActionType("START");
        log.setActionAt(nine);
        log.setBeforeStatus("READY");
        log.setAfterStatus("IN_PROGRESS");
        log.setOperatorId(2L);
        log.setReason("开始");
        log.setExtensionMinutes(15);
        source.setRecords(List.of(log));
        source.setTotal(1L);
        when(executionLogMapper.selectPage(any(Page.class), any())).thenReturn(source);

        var result = service.page(query);

        assertEquals(1, result.getRecords().size());
        MeetingExecutionLogVO vo = result.getRecords().get(0);
        assertEquals("70", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("10", vo.getMeetingId());
        assertEquals("START", vo.getActionType());
        assertEquals("2026-12-20 09:00:00", vo.getActionAt());
        assertEquals("READY", vo.getBeforeStatus());
        assertEquals("IN_PROGRESS", vo.getAfterStatus());
        assertEquals("2", vo.getOperatorId());
        assertEquals("开始", vo.getReason());
        assertEquals(15, vo.getExtensionMinutes());

        when(executionLogMapper.selectPage(any(Page.class), any())).thenReturn(null);
        var empty = service.page(query);
        assertEquals(0L, empty.getTotal());
        assertTrue(empty.getRecords().isEmpty());
    }

    @Test
    void detail_enforcesCompanyAndMapsVo() {
        MeetingExecutionLog log = new MeetingExecutionLog();
        log.setId(70L);
        log.setCompanyId(1L);
        log.setMeetingId(10L);
        log.setActionType("PAUSE");
        log.setActionAt(ten);
        when(executionLogMapper.selectById(70L)).thenReturn(log);

        MeetingExecutionLogVO vo = service.detail(1L, 70L);
        assertEquals("70", vo.getId());
        assertEquals("PAUSE", vo.getActionType());

        assertEquals("会议执行日志不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.detail(2L, 70L)).getMessage());
        assertEquals("执行日志ID不能为空",
                assertThrows(ServiceException.class, () -> service.detail(1L, null)).getMessage());
        when(executionLogMapper.selectById(71L)).thenReturn(null);
        assertEquals("会议执行日志不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.detail(1L, 71L)).getMessage());
    }
}
