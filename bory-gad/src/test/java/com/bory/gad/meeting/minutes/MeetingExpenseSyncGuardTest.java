package com.bory.gad.meeting.minutes;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.minutes.constants.MeetingMinutesConstants;
import com.bory.gad.meeting.minutes.domain.MeetingExpense;
import com.bory.gad.meeting.minutes.domain.MeetingExpenseLine;
import com.bory.gad.meeting.minutes.domain.MeetingExpenseSyncLog;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseSyncFailRequest;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseSyncLogQuery;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseSyncReverseRequest;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseSyncSuccessRequest;
import com.bory.gad.meeting.minutes.dto.MeetingExpenseSyncTriggerRequest;
import com.bory.gad.meeting.minutes.mapper.MeetingExpenseLineMapper;
import com.bory.gad.meeting.minutes.mapper.MeetingExpenseMapper;
import com.bory.gad.meeting.minutes.mapper.MeetingExpenseSyncLogMapper;
import com.bory.gad.meeting.minutes.service.impl.MeetingExpenseSyncServiceImpl;
import com.bory.gad.meeting.minutes.service.impl.MeetingExpenseSyncTxService;
import com.bory.gad.meeting.minutes.vo.MeetingExpenseSyncCheckVO;
import com.bory.gad.meeting.minutes.vo.MeetingExpenseSyncLogVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 会议费用归集交接编排守卫（05.7 #8 幂等交接协议，不调用 GAD-10）：
 * trigger 首次建 PENDING（sync_key 固定、payload JSON、attempt=1）、幂等重放防重复、
 * 已有 PENDING/FAILED 复用原记录重试、SUCCESS/REVERSED 拒绝重复；
 * mark-success 同目标幂等静默返回/异目标拒绝/未 SUCCESS 校验；mark-failed 成功态拒绝；
 * reverse 仅 SUCCESS+SYNCED；check 只读对账差异清单；分页/详情公司隔离。
 */
class MeetingExpenseSyncGuardTest extends MinutesGuardTestBase {

    private MeetingExpenseSyncTxService txService;

    private MeetingExpenseSyncLogMapper syncLogMapper;

    private MeetingExpenseMapper expenseMapper;

    private MeetingExpenseLineMapper lineMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private MeetingExpenseSyncServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(MeetingExpenseSyncTxService.class);
        syncLogMapper = mock(MeetingExpenseSyncLogMapper.class);
        expenseMapper = mock(MeetingExpenseMapper.class);
        lineMapper = mock(MeetingExpenseLineMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new MeetingExpenseSyncServiceImpl(txService, syncLogMapper, expenseMapper, lineMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("key")).thenReturn("key");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(syncLogMapper.selectList(any())).thenReturn(List.of());
    }

    private MeetingExpense expense(long id, long companyId, String registrationStatus, String collectStatus,
                                   Long gad10ExpenseId) {
        MeetingExpense entity = new MeetingExpense();
        entity.setId(id);
        entity.setCompanyId(companyId);
        entity.setExpenseNo("GAD-ME000001");
        entity.setMeetingId(10L);
        entity.setExpenseType("VENUE");
        entity.setExpenseDate(LocalDate.of(2026, 12, 18));
        entity.setExpenseDescription("场地租赁");
        entity.setSupplierId(50L);
        entity.setQuantity(new BigDecimal("2"));
        entity.setUnitPrice(new BigDecimal("1000.50"));
        entity.setAmount(new BigDecimal("2001.00"));
        entity.setTaxAmount(new BigDecimal("120.06"));
        entity.setCurrencyCode("CNY");
        entity.setExchangeRate(new BigDecimal("1"));
        entity.setBaseCurrencyAmount(new BigDecimal("2001.00"));
        entity.setCostCenterId(60L);
        entity.setExpenseCategoryId(70L);
        entity.setRegisteredBy(5L);
        entity.setRegisteredAt(LocalDateTime.of(2026, 12, 18, 10, 0));
        entity.setConfirmedBy(3L);
        entity.setConfirmedAt(LocalDateTime.of(2026, 12, 18, 11, 0));
        entity.setRegistrationStatus(registrationStatus);
        entity.setGad10CollectStatus(collectStatus);
        entity.setGad10ExpenseId(gad10ExpenseId);
        entity.setRemark("含茶歇布置");
        return entity;
    }

    private MeetingExpenseLine expenseLine(long id, int lineNo) {
        MeetingExpenseLine line = new MeetingExpenseLine();
        line.setId(id);
        line.setExpenseId(100L);
        line.setLineNo(lineNo);
        line.setExpenseItem("场地费");
        line.setExpenseDescription("明细说明");
        line.setQuantity(new BigDecimal("2"));
        line.setUnitCode("次");
        line.setUnitPrice(new BigDecimal("1000.50"));
        line.setAmount(new BigDecimal("2001.00"));
        line.setTaxAmount(new BigDecimal("120.06"));
        line.setCurrencyCode("CNY");
        line.setSourceServiceLineId(503L);
        return line;
    }

    private MeetingExpenseSyncLog logEntity(long id, long companyId, Long expenseId, String syncStatus) {
        MeetingExpenseSyncLog log = new MeetingExpenseSyncLog();
        log.setId(id);
        log.setCompanyId(companyId);
        log.setExpenseId(expenseId);
        log.setSyncKey(MeetingMinutesConstants.SYNC_KEY_PREFIX + expenseId);
        log.setTargetModule(MeetingMinutesConstants.SYNC_TARGET_MODULE);
        log.setPayloadSnapshot("{}");
        log.setSyncStatus(syncStatus);
        log.setAttemptCount(1);
        log.setLastAttemptAt(LocalDateTime.of(2026, 12, 18, 12, 0));
        log.setCreatedAt(LocalDateTime.of(2026, 12, 18, 12, 0));
        log.setUpdatedAt(LocalDateTime.of(2026, 12, 18, 12, 0));
        return log;
    }

    private MeetingExpenseSyncTriggerRequest triggerReq(Long expenseId) {
        MeetingExpenseSyncTriggerRequest request = new MeetingExpenseSyncTriggerRequest();
        request.setCompanyId(1L);
        request.setExpenseId(expenseId);
        return request;
    }

    private MeetingExpenseSyncSuccessRequest successReq(Long targetRecordId, String message) {
        MeetingExpenseSyncSuccessRequest request = new MeetingExpenseSyncSuccessRequest();
        request.setTargetRecordId(targetRecordId);
        request.setResultMessage(message);
        return request;
    }

    private MeetingExpenseSyncFailRequest failReq(String message) {
        MeetingExpenseSyncFailRequest request = new MeetingExpenseSyncFailRequest();
        request.setResultMessage(message);
        return request;
    }

    private MeetingExpenseSyncReverseRequest reverseReq(String reason) {
        MeetingExpenseSyncReverseRequest request = new MeetingExpenseSyncReverseRequest();
        request.setReason(reason);
        return request;
    }

    // ------------------------------------------------------------ 发起归集

    @Test
    void triggerCreatesPendingLogWithFixedSyncKeyPayloadSnapshotAndAttemptOne() {
        when(expenseMapper.selectById(100L)).thenReturn(expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, MeetingMinutesConstants.COLLECT_PENDING, null));
        when(lineMapper.selectList(any())).thenReturn(List.of(expenseLine(200L, 1)));
        when(txService.triggerNew(any(MeetingExpenseSyncLog.class), any(MeetingExpense.class), any(),
                anyString(), anyString())).thenAnswer(invocation -> {
            invocation.<MeetingExpenseSyncLog>getArgument(0).setId(500L);
            return 500L;
        });

        String result = service.trigger(triggerReq(100L), "key");

        assertEquals("500", result);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<MeetingExpenseSyncLog> logCaptor = ArgumentCaptor.forClass(MeetingExpenseSyncLog.class);
        ArgumentCaptor<MeetingExpense> expenseCaptor = ArgumentCaptor.forClass(MeetingExpense.class);
        verify(txService).triggerNew(logCaptor.capture(), expenseCaptor.capture(), eq(operator), eq("key"),
                anyString());
        MeetingExpenseSyncLog saved = logCaptor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(100L, saved.getExpenseId());
        assertEquals("GAD-MEETING-EXPENSE-100", saved.getSyncKey());
        assertEquals("GAD-10", saved.getTargetModule());
        assertEquals(MeetingMinutesConstants.SYNC_STATUS_PENDING, saved.getSyncStatus());
        assertNull(saved.getAttemptCount());
        String payload = saved.getPayloadSnapshot();
        assertTrue(payload.contains("\"companyId\":\"1\""));
        assertTrue(payload.contains("\"expenseId\":\"100\""));
        assertTrue(payload.contains("\"expenseNo\":\"GAD-ME000001\""));
        assertTrue(payload.contains("\"meetingId\":\"10\""));
        assertTrue(payload.contains("\"expenseType\":\"VENUE\""));
        assertTrue(payload.contains("\"expenseDate\":\"2026-12-18\""));
        assertTrue(payload.contains("\"amount\":\"2001.00\""));
        assertTrue(payload.contains("\"currencyCode\":\"CNY\""));
        assertTrue(payload.contains("\"registeredBy\":\"5\""));
        assertTrue(payload.contains("\"confirmedBy\":\"3\""));
        assertTrue(payload.contains("\"lines\":[{"));
        assertTrue(payload.contains("\"lineNo\":1"));
        assertTrue(payload.contains("\"expenseItem\":\"场地费\""));
        assertTrue(payload.contains("\"sourceServiceLineId\":\"503\""));
        assertEquals(100L, expenseCaptor.getValue().getId());
        verify(expenseMapper, never()).update(any(), any());
        verify(syncLogMapper, never()).insert(any(MeetingExpenseSyncLog.class));
    }

    @Test
    void triggerReplaysIdempotentResultWithoutLoadingExpense() {
        when(idempotencyGuard.findReplayResult(anyString(), eq("key"), anyString())).thenReturn(500L);

        String result = service.trigger(triggerReq(100L), "key");

        assertEquals("500", result);
        verifyNoInteractions(expenseMapper);
        verifyNoInteractions(lineMapper);
        verifyNoInteractions(txService);
    }

    @Test
    void triggerRejectsNonConfirmedExpenseAndLockedCollectStatuses() {
        assertMessage("请求体不能为空", () -> service.trigger(null, "key"));
        MeetingExpenseSyncTriggerRequest noCompany = triggerReq(100L);
        noCompany.setCompanyId(null);
        assertMessage("缺少公司ID", () -> service.trigger(noCompany, "key"));

        when(expenseMapper.selectById(100L)).thenReturn(expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_SUBMITTED, MeetingMinutesConstants.COLLECT_PENDING, null));
        assertMessage("仅已确认的会议费用允许发起归集，当前状态：SUBMITTED",
                () -> service.trigger(triggerReq(100L), "key"));

        when(expenseMapper.selectById(100L)).thenReturn(expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, MeetingMinutesConstants.COLLECT_SYNCED, 900L));
        assertMessage("会议费用已归集成功，禁止重复发起归集", () -> service.trigger(triggerReq(100L), "key"));

        when(expenseMapper.selectById(100L)).thenReturn(expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, MeetingMinutesConstants.COLLECT_REVERSED, 900L));
        assertMessage("会议费用归集已冲销，禁止再次发起归集", () -> service.trigger(triggerReq(100L), "key"));

        when(expenseMapper.selectById(100L)).thenReturn(expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, null, null));
        assertMessage("当前归集状态不允许发起归集：null", () -> service.trigger(triggerReq(100L), "key"));

        when(expenseMapper.selectById(101L)).thenReturn(expense(101L, 2L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, MeetingMinutesConstants.COLLECT_PENDING, null));
        assertMessage("会议费用不存在或无权访问", () -> service.trigger(triggerReq(101L), "key"));
        when(expenseMapper.selectById(102L)).thenReturn(null);
        assertMessage("会议费用不存在或无权访问", () -> service.trigger(triggerReq(102L), "key"));
        assertMessage("会议费用ID不能为空", () -> service.trigger(triggerReq(null), "key"));
        verifyNoInteractions(lineMapper);
        verifyNoInteractions(txService);
    }

    @Test
    void triggerRejectsExistingSuccessOrReversedLogAndReusesRetryableLog() {
        MeetingExpense confirmed = expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, MeetingMinutesConstants.COLLECT_FAILED, null);
        when(expenseMapper.selectById(100L)).thenReturn(confirmed);

        when(syncLogMapper.selectList(any())).thenReturn(List.of(
                logEntity(500L, 1L, 100L, MeetingMinutesConstants.SYNC_STATUS_SUCCESS)));
        assertMessage("费用归集已成功，禁止重复发起归集", () -> service.trigger(triggerReq(100L), "key"));

        when(syncLogMapper.selectList(any())).thenReturn(List.of(
                logEntity(500L, 1L, 100L, MeetingMinutesConstants.SYNC_STATUS_REVERSED)));
        assertMessage("费用归集已冲销，禁止再次发起归集", () -> service.trigger(triggerReq(100L), "key"));

        when(syncLogMapper.selectList(any())).thenReturn(List.of(logEntity(500L, 1L, 100L, "UNKNOWN")));
        assertMessage("当前归集交接状态不允许重试：UNKNOWN", () -> service.trigger(triggerReq(100L), "key"));
        verifyNoInteractions(txService);

        MeetingExpenseSyncLog failed = logEntity(500L, 1L, 100L, MeetingMinutesConstants.SYNC_STATUS_FAILED);
        when(syncLogMapper.selectList(any())).thenReturn(List.of(failed));
        String result = service.trigger(triggerReq(100L), "key");
        assertEquals("500", result);
        verify(txService).retry(eq(failed), eq(confirmed), eq("重新发起会议费用归集"), eq(operator), eq("key"),
                anyString());
        verify(txService, never()).triggerNew(any(), any(), any(), anyString(), anyString());
        verifyNoInteractions(lineMapper);
    }

    // ------------------------------------------------------------ 重试

    @Test
    void retryReusesLogAndRejectsSuccessReversedOtherStatesAndExpenseMismatch() {
        assertMessage("缺少公司ID", () -> service.retry(null, 500L, "key"));
        assertMessage("归集交接记录ID不能为空", () -> service.retry(1L, null, "key"));

        when(syncLogMapper.selectById(500L)).thenReturn(
                logEntity(500L, 1L, 100L, MeetingMinutesConstants.SYNC_STATUS_SUCCESS));
        assertMessage("归集已成功，无需重试", () -> service.retry(1L, 500L, "key"));

        when(syncLogMapper.selectById(500L)).thenReturn(
                logEntity(500L, 1L, 100L, MeetingMinutesConstants.SYNC_STATUS_REVERSED));
        assertMessage("归集已冲销，禁止重试", () -> service.retry(1L, 500L, "key"));

        when(syncLogMapper.selectById(500L)).thenReturn(logEntity(500L, 1L, 100L, "UNKNOWN"));
        assertMessage("当前归集状态不允许重试：UNKNOWN", () -> service.retry(1L, 500L, "key"));

        when(syncLogMapper.selectById(500L)).thenReturn(
                logEntity(500L, 1L, 100L, MeetingMinutesConstants.SYNC_STATUS_FAILED));
        when(expenseMapper.selectById(100L)).thenReturn(expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_SUBMITTED, MeetingMinutesConstants.COLLECT_FAILED, null));
        assertMessage("仅已确认的会议费用允许重试归集", () -> service.retry(1L, 500L, "key"));

        when(expenseMapper.selectById(100L)).thenReturn(expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, MeetingMinutesConstants.COLLECT_SYNCED, 900L));
        assertMessage("会议费用已归集成功，禁止重试", () -> service.retry(1L, 500L, "key"));

        when(expenseMapper.selectById(100L)).thenReturn(expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, MeetingMinutesConstants.COLLECT_REVERSED, 900L));
        assertMessage("会议费用归集已冲销，禁止重试", () -> service.retry(1L, 500L, "key"));

        when(expenseMapper.selectById(100L)).thenReturn(expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, null, null));
        assertMessage("会议费用当前归集状态不允许重试：null", () -> service.retry(1L, 500L, "key"));
        verifyNoInteractions(txService);

        MeetingExpenseSyncLog failed = logEntity(500L, 1L, 100L, MeetingMinutesConstants.SYNC_STATUS_FAILED);
        MeetingExpense collectFailed = expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, MeetingMinutesConstants.COLLECT_FAILED, null);
        when(syncLogMapper.selectById(500L)).thenReturn(failed);
        when(expenseMapper.selectById(100L)).thenReturn(collectFailed);

        service.retry(1L, 500L, "key");

        verify(companyScopeResolver, atLeastOnce()).assertWritable(2L, 1L);
        verify(txService).retry(eq(failed), eq(collectFailed), eq("重试会议费用归集"), eq(operator), eq("key"),
                anyString());

        when(syncLogMapper.selectById(501L)).thenReturn(logEntity(501L, 2L, 100L,
                MeetingMinutesConstants.SYNC_STATUS_PENDING));
        assertMessage("归集交接记录不存在或无权访问", () -> service.retry(1L, 501L, "key"));
    }

    @Test
    void retryReplaysIdempotentResultWithoutLoadingLog() {
        when(idempotencyGuard.findReplayResult(anyString(), eq("key"), anyString())).thenReturn(500L);

        service.retry(1L, 500L, "key");

        verifyNoInteractions(syncLogMapper);
        verifyNoInteractions(expenseMapper);
        verifyNoInteractions(txService);
    }

    // ------------------------------------------------------------ 成功回写

    @Test
    void markSuccessWritesBackForRetryableLogAndConfirmedExpense() {
        MeetingExpenseSyncLog pending = logEntity(500L, 1L, 100L, MeetingMinutesConstants.SYNC_STATUS_PENDING);
        MeetingExpense confirmed = expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, MeetingMinutesConstants.COLLECT_PENDING, null);
        when(syncLogMapper.selectById(500L)).thenReturn(pending);
        when(expenseMapper.selectById(100L)).thenReturn(confirmed);

        service.markSuccess(1L, 500L, successReq(900L, " GAD-10 已入账 "), "key");

        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(txService).markSuccess(eq(pending), eq(confirmed), eq(900L), eq("GAD-10 已入账"), eq(operator),
                eq("key"), anyString());

        MeetingExpenseSyncLog failed = logEntity(501L, 1L, 100L, MeetingMinutesConstants.SYNC_STATUS_FAILED);
        MeetingExpense collectFailed = expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, MeetingMinutesConstants.COLLECT_FAILED, null);
        when(syncLogMapper.selectById(501L)).thenReturn(failed);
        when(expenseMapper.selectById(100L)).thenReturn(collectFailed);

        service.markSuccess(1L, 501L, successReq(901L, null), "key");

        verify(txService).markSuccess(eq(failed), eq(collectFailed), eq(901L), isNull(), eq(operator),
                eq("key"), anyString());
    }

    @Test
    void markSuccessValidatesRequestTargetLogStatusExpenseConfirmAndCollectState() {
        assertMessage("请求体不能为空", () -> service.markSuccess(1L, 500L, null, "key"));
        assertMessage("归集交接记录ID不能为空", () -> service.markSuccess(1L, 0L, successReq(900L, null), "key"));
        assertMessage("目标费用记录ID不能为空", () -> service.markSuccess(1L, 500L, successReq(null, null), "key"));
        assertMessage("归集结果说明超长，最多 2000 字符",
                () -> service.markSuccess(1L, 500L, successReq(900L, "M".repeat(2001)), "key"));

        when(syncLogMapper.selectById(500L)).thenReturn(
                logEntity(500L, 1L, 100L, MeetingMinutesConstants.SYNC_STATUS_REVERSED));
        assertMessage("归集记录已冲销，不允许标记成功",
                () -> service.markSuccess(1L, 500L, successReq(900L, null), "key"));

        when(syncLogMapper.selectById(500L)).thenReturn(logEntity(500L, 1L, 100L, "UNKNOWN"));
        assertMessage("当前归集状态不允许标记成功：UNKNOWN",
                () -> service.markSuccess(1L, 500L, successReq(900L, null), "key"));

        when(syncLogMapper.selectById(500L)).thenReturn(
                logEntity(500L, 1L, 100L, MeetingMinutesConstants.SYNC_STATUS_PENDING));
        when(expenseMapper.selectById(100L)).thenReturn(expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_DRAFT, MeetingMinutesConstants.COLLECT_PENDING, null));
        assertMessage("会议费用未确认，不能回写归集结果",
                () -> service.markSuccess(1L, 500L, successReq(900L, null), "key"));

        when(expenseMapper.selectById(100L)).thenReturn(expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, MeetingMinutesConstants.COLLECT_REVERSED, 900L));
        assertMessage("会议费用归集已冲销，不允许标记成功",
                () -> service.markSuccess(1L, 500L, successReq(900L, null), "key"));

        when(expenseMapper.selectById(100L)).thenReturn(expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, MeetingMinutesConstants.COLLECT_SYNCED, 900L));
        assertMessage("会议费用已归集成功，不允许重复标记成功",
                () -> service.markSuccess(1L, 500L, successReq(900L, null), "key"));

        when(expenseMapper.selectById(100L)).thenReturn(expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, null, null));
        assertMessage("会议费用当前归集状态不允许标记成功：null",
                () -> service.markSuccess(1L, 500L, successReq(900L, null), "key"));

        when(syncLogMapper.selectById(501L)).thenReturn(logEntity(501L, 2L, 100L,
                MeetingMinutesConstants.SYNC_STATUS_PENDING));
        assertMessage("归集交接记录不存在或无权访问",
                () -> service.markSuccess(1L, 501L, successReq(900L, null), "key"));
        verifyNoInteractions(txService);
    }

    @Test
    void markSuccess_isIdempotentSilentWhenAlreadySuccessWithSameTargetAndRejectsOtherTarget() {
        MeetingExpenseSyncLog success = logEntity(500L, 1L, 100L, MeetingMinutesConstants.SYNC_STATUS_SUCCESS);
        success.setTargetRecordId(900L);
        when(syncLogMapper.selectById(500L)).thenReturn(success);
        when(expenseMapper.selectById(100L)).thenReturn(expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, MeetingMinutesConstants.COLLECT_SYNCED, 900L));

        service.markSuccess(1L, 500L, successReq(900L, "重复回写"), "key");

        verify(txService, never()).markSuccess(any(), any(), any(), any(), any(), anyString(), anyString());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());

        assertMessage("归集记录已成功并绑定其他目标记录，禁止重复登记",
                () -> service.markSuccess(1L, 500L, successReq(901L, null), "key"));

        when(expenseMapper.selectById(100L)).thenReturn(expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, MeetingMinutesConstants.COLLECT_FAILED, 900L));
        assertMessage("费用归集状态与成功回写不一致，请先核对",
                () -> service.markSuccess(1L, 500L, successReq(900L, null), "key"));

        when(expenseMapper.selectById(100L)).thenReturn(expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, MeetingMinutesConstants.COLLECT_SYNCED, 901L));
        assertMessage("费用归集状态与成功回写不一致，请先核对",
                () -> service.markSuccess(1L, 500L, successReq(900L, null), "key"));
        verifyNoInteractions(txService);
    }

    @Test
    void markSuccess_replaysIdempotentResultWithoutLoadingLog() {
        when(idempotencyGuard.findReplayResult(anyString(), eq("key"), anyString())).thenReturn(500L);

        service.markSuccess(1L, 500L, successReq(900L, null), "key");

        verifyNoInteractions(syncLogMapper);
        verifyNoInteractions(txService);
    }

    // ------------------------------------------------------------ 失败回写

    @Test
    void markFailedValidatesReasonAndStatusesThenDelegates() {
        assertMessage("请求体不能为空", () -> service.markFailed(1L, 500L, null, "key"));
        assertMessage("失败原因不能为空", () -> service.markFailed(1L, 500L, failReq("  "), "key"));
        assertMessage("失败原因超长，最多 2000 字符",
                () -> service.markFailed(1L, 500L, failReq("F".repeat(2001)), "key"));

        when(syncLogMapper.selectById(500L)).thenReturn(
                logEntity(500L, 1L, 100L, MeetingMinutesConstants.SYNC_STATUS_SUCCESS));
        assertMessage("归集记录已成功，不可标记失败",
                () -> service.markFailed(1L, 500L, failReq("GAD-10 接口超时"), "key"));

        when(syncLogMapper.selectById(500L)).thenReturn(
                logEntity(500L, 1L, 100L, MeetingMinutesConstants.SYNC_STATUS_REVERSED));
        assertMessage("归集记录已冲销，不可标记失败",
                () -> service.markFailed(1L, 500L, failReq("GAD-10 接口超时"), "key"));

        when(syncLogMapper.selectById(500L)).thenReturn(logEntity(500L, 1L, 100L, "UNKNOWN"));
        assertMessage("当前归集状态不允许标记失败：UNKNOWN",
                () -> service.markFailed(1L, 500L, failReq("GAD-10 接口超时"), "key"));

        when(syncLogMapper.selectById(500L)).thenReturn(
                logEntity(500L, 1L, 100L, MeetingMinutesConstants.SYNC_STATUS_PENDING));
        when(expenseMapper.selectById(100L)).thenReturn(expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_SUBMITTED, MeetingMinutesConstants.COLLECT_PENDING, null));
        assertMessage("会议费用未确认，不能回写归集结果",
                () -> service.markFailed(1L, 500L, failReq("GAD-10 接口超时"), "key"));

        when(expenseMapper.selectById(100L)).thenReturn(expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, MeetingMinutesConstants.COLLECT_REVERSED, 900L));
        assertMessage("会议费用归集已冲销，不可标记失败",
                () -> service.markFailed(1L, 500L, failReq("GAD-10 接口超时"), "key"));

        when(expenseMapper.selectById(100L)).thenReturn(expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, MeetingMinutesConstants.COLLECT_SYNCED, 900L));
        assertMessage("会议费用已归集成功，不可标记失败",
                () -> service.markFailed(1L, 500L, failReq("GAD-10 接口超时"), "key"));

        when(expenseMapper.selectById(100L)).thenReturn(expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, null, null));
        assertMessage("会议费用当前归集状态不允许标记失败：null",
                () -> service.markFailed(1L, 500L, failReq("GAD-10 接口超时"), "key"));
        verifyNoInteractions(txService);

        MeetingExpenseSyncLog pending = logEntity(500L, 1L, 100L, MeetingMinutesConstants.SYNC_STATUS_PENDING);
        MeetingExpense confirmed = expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, MeetingMinutesConstants.COLLECT_PENDING, null);
        when(syncLogMapper.selectById(500L)).thenReturn(pending);
        when(expenseMapper.selectById(100L)).thenReturn(confirmed);

        service.markFailed(1L, 500L, failReq(" GAD-10 接口超时 "), "key");

        verify(txService).markFailed(eq(pending), eq(confirmed), eq("GAD-10 接口超时"), eq(operator), eq("key"),
                anyString());
    }

    @Test
    void markFailed_replaysIdempotentResultWithoutLoadingLog() {
        when(idempotencyGuard.findReplayResult(anyString(), eq("key"), anyString())).thenReturn(500L);

        service.markFailed(1L, 500L, failReq("GAD-10 接口超时"), "key");

        verifyNoInteractions(syncLogMapper);
        verifyNoInteractions(txService);
    }

    // ------------------------------------------------------------ 冲销

    @Test
    void reverseValidatesReasonAndOnlyAllowsSuccessWithSyncedExpense() {
        assertMessage("请求体不能为空", () -> service.reverse(1L, 500L, null, "key"));
        assertMessage("冲销原因不能为空", () -> service.reverse(1L, 500L, reverseReq("  "), "key"));
        assertMessage("冲销原因超长，最多 1000 字符",
                () -> service.reverse(1L, 500L, reverseReq("R".repeat(1001)), "key"));

        when(syncLogMapper.selectById(500L)).thenReturn(
                logEntity(500L, 1L, 100L, MeetingMinutesConstants.SYNC_STATUS_REVERSED));
        assertMessage("归集记录已冲销，不允许重复冲销",
                () -> service.reverse(1L, 500L, reverseReq("重复入账"), "key"));

        when(syncLogMapper.selectById(500L)).thenReturn(
                logEntity(500L, 1L, 100L, MeetingMinutesConstants.SYNC_STATUS_FAILED));
        assertMessage("仅已归集成功（SUCCESS）的交接记录允许冲销，当前状态：FAILED",
                () -> service.reverse(1L, 500L, reverseReq("重复入账"), "key"));

        when(syncLogMapper.selectById(500L)).thenReturn(
                logEntity(500L, 1L, 100L, MeetingMinutesConstants.SYNC_STATUS_SUCCESS));
        when(expenseMapper.selectById(100L)).thenReturn(expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_DRAFT, MeetingMinutesConstants.COLLECT_SYNCED, 900L));
        assertMessage("会议费用未确认，不可冲销",
                () -> service.reverse(1L, 500L, reverseReq("重复入账"), "key"));

        when(expenseMapper.selectById(100L)).thenReturn(expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, MeetingMinutesConstants.COLLECT_REVERSED, 900L));
        assertMessage("会议费用归集已冲销，不可冲销",
                () -> service.reverse(1L, 500L, reverseReq("重复入账"), "key"));

        when(expenseMapper.selectById(100L)).thenReturn(expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, MeetingMinutesConstants.COLLECT_FAILED, null));
        assertMessage("会议费用当前归集状态不允许冲销：FAILED",
                () -> service.reverse(1L, 500L, reverseReq("重复入账"), "key"));
        verifyNoInteractions(txService);

        MeetingExpenseSyncLog success = logEntity(500L, 1L, 100L, MeetingMinutesConstants.SYNC_STATUS_SUCCESS);
        success.setTargetRecordId(900L);
        MeetingExpense synced = expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, MeetingMinutesConstants.COLLECT_SYNCED, 900L);
        when(syncLogMapper.selectById(500L)).thenReturn(success);
        when(expenseMapper.selectById(100L)).thenReturn(synced);

        service.reverse(1L, 500L, reverseReq(" 重复入账 "), "key");

        verify(txService).reverse(eq(success), eq(synced), eq("重复入账"), eq(operator), eq("key"), anyString());
    }

    @Test
    void reverse_replaysIdempotentResultWithoutLoadingLog() {
        when(idempotencyGuard.findReplayResult(anyString(), eq("key"), anyString())).thenReturn(500L);

        service.reverse(1L, 500L, reverseReq("重复入账"), "key");

        verifyNoInteractions(syncLogMapper);
        verifyNoInteractions(txService);
    }

    // ------------------------------------------------------------ 对账 check

    @Test
    void check_consistentWhenPendingExpenseWithoutLog() {
        when(expenseMapper.selectById(100L)).thenReturn(expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, MeetingMinutesConstants.COLLECT_PENDING, null));

        MeetingExpenseSyncCheckVO vo = service.check(1L, 100L);

        assertEquals("100", vo.getExpenseId());
        assertEquals("GAD-ME000001", vo.getExpenseNo());
        assertEquals("PENDING", vo.getExpenseCollectStatus());
        assertNull(vo.getGad10ExpenseId());
        assertEquals("GAD-MEETING-EXPENSE-100", vo.getSyncKey());
        assertNull(vo.getSyncLogId());
        assertNull(vo.getSyncStatus());
        assertTrue(vo.getConsistent());
        assertNotNull(vo.getDifferences());
        assertTrue(vo.getDifferences().isEmpty());
        assertNotNull(vo.getCheckedAt());
        verify(expenseMapper, never()).update(any(), any());
        verify(syncLogMapper, never()).update(any(), any());
    }

    @Test
    void check_reportsDifferencesWhenLogMissingButExpenseAlreadyCollectingOrBound() {
        when(expenseMapper.selectById(100L)).thenReturn(expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, MeetingMinutesConstants.COLLECT_FAILED, 900L));

        MeetingExpenseSyncCheckVO vo = service.check(1L, 100L);

        assertFalse(vo.getConsistent());
        assertEquals(2, vo.getDifferences().size());
        assertTrue(vo.getDifferences().get(0).contains("费用归集状态为 FAILED，但缺少对应的归集交接记录"));
        assertTrue(vo.getDifferences().get(1).contains("费用已绑定 GAD-10 记录ID 900，但缺少对应的归集交接记录"));
    }

    @Test
    void check_consistentWhenSuccessLogMatchesSyncedExpense() {
        when(expenseMapper.selectById(100L)).thenReturn(expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, MeetingMinutesConstants.COLLECT_SYNCED, 900L));
        MeetingExpenseSyncLog success = logEntity(500L, 1L, 100L, MeetingMinutesConstants.SYNC_STATUS_SUCCESS);
        success.setTargetRecordId(900L);
        success.setAttemptCount(2);
        when(syncLogMapper.selectList(any())).thenReturn(List.of(success));

        MeetingExpenseSyncCheckVO vo = service.check(1L, 100L);

        assertEquals("500", vo.getSyncLogId());
        assertEquals("SUCCESS", vo.getSyncStatus());
        assertEquals("900", vo.getTargetRecordId());
        assertEquals(2, vo.getAttemptCount());
        assertTrue(vo.getConsistent());
        assertTrue(vo.getDifferences().isEmpty());
    }

    @Test
    void check_reportsAllMismatchCategories() {
        when(expenseMapper.selectById(100L)).thenReturn(expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, MeetingMinutesConstants.COLLECT_PENDING, null));
        MeetingExpenseSyncLog mismatch = logEntity(500L, 2L, 999L, MeetingMinutesConstants.SYNC_STATUS_SUCCESS);
        mismatch.setTargetRecordId(null);
        when(syncLogMapper.selectList(any())).thenReturn(List.of(mismatch));

        MeetingExpenseSyncCheckVO vo = service.check(1L, 100L);

        assertFalse(vo.getConsistent());
        List<String> diffs = vo.getDifferences();
        assertEquals(4, diffs.size());
        assertTrue(diffs.stream().anyMatch(d -> d.contains("费用归集状态(PENDING)与交接记录状态(SUCCESS)不一致，期望费用归集状态为 SYNCED")));
        assertTrue(diffs.stream().anyMatch(d -> d.contains("交接记录关联费用ID(999)与当前费用ID(100)不一致")));
        assertTrue(diffs.stream().anyMatch(d -> d.contains("交接记录所属公司(2)与当前公司(1)不一致")));
        assertTrue(diffs.stream().anyMatch(d -> d.contains("归集交接记录已成功但缺少目标记录ID")));
        verify(syncLogMapper, never()).update(any(), any());
        verify(syncLogMapper, never()).insert(any(MeetingExpenseSyncLog.class));
    }

    @Test
    void check_reportsUnknownSyncStatusAndTargetRecordMismatch() {
        when(expenseMapper.selectById(100L)).thenReturn(expense(100L, 1L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, MeetingMinutesConstants.COLLECT_FAILED, 900L));
        MeetingExpenseSyncLog unknown = logEntity(500L, 1L, 100L, "WEIRD");
        unknown.setTargetRecordId(901L);
        when(syncLogMapper.selectList(any())).thenReturn(List.of(unknown));

        MeetingExpenseSyncCheckVO vo = service.check(1L, 100L);

        assertFalse(vo.getConsistent());
        assertEquals(2, vo.getDifferences().size());
        assertTrue(vo.getDifferences().stream().anyMatch(d -> d.contains("归集交接记录状态异常：WEIRD")));
        assertTrue(vo.getDifferences().stream().anyMatch(d -> d.contains("交接记录目标记录ID(901)与费用登记 GAD-10 记录ID(900)不一致")));
    }

    @Test
    void check_validatesCompanyExpenseIdAndAccess() {
        assertMessage("缺少公司ID", () -> service.check(null, 100L));
        assertMessage("会议费用ID不能为空", () -> service.check(1L, null));
        assertMessage("会议费用不存在或无权访问", () -> service.check(1L, 100L));

        when(expenseMapper.selectById(100L)).thenReturn(expense(100L, 2L,
                MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED, MeetingMinutesConstants.COLLECT_PENDING, null));
        assertMessage("会议费用不存在或无权访问", () -> service.check(1L, 100L));
        verifyNoInteractions(syncLogMapper);
    }

    // ------------------------------------------------------------ 查询

    @Test
    void detail_mapsLogVoAndIsCompanyIsolated() {
        MeetingExpenseSyncLog log = logEntity(500L, 1L, 100L, MeetingMinutesConstants.SYNC_STATUS_FAILED);
        log.setTargetRecordId(900L);
        log.setAttemptCount(3);
        log.setResultMessage("GAD-10 超时");
        when(syncLogMapper.selectById(500L)).thenReturn(log);

        MeetingExpenseSyncLogVO vo = service.detail(1L, 500L);

        assertEquals("500", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("100", vo.getExpenseId());
        assertEquals("GAD-MEETING-EXPENSE-100", vo.getSyncKey());
        assertEquals("GAD-10", vo.getTargetModule());
        assertEquals("900", vo.getTargetRecordId());
        assertEquals("{}", vo.getPayloadSnapshot());
        assertEquals("FAILED", vo.getSyncStatus());
        assertEquals(3, vo.getAttemptCount());
        assertEquals("2026-12-18 12:00:00", vo.getLastAttemptAt());
        assertEquals("GAD-10 超时", vo.getResultMessage());
        assertEquals("2026-12-18 12:00:00", vo.getCreatedAt());
        assertEquals("2026-12-18 12:00:00", vo.getUpdatedAt());

        assertMessage("归集交接记录不存在或无权访问", () -> service.detail(2L, 500L));
        assertMessage("归集交接记录ID不能为空", () -> service.detail(1L, null));
        when(syncLogMapper.selectById(501L)).thenReturn(null);
        assertMessage("归集交接记录不存在或无权访问", () -> service.detail(1L, 501L));
    }

    @Test
    void page_isolatesCompanyValidatesStatusAndMapsRecords() {
        assertMessage("查询条件不能为空", () -> service.page(null));
        assertMessage("缺少公司ID", () -> service.page(new MeetingExpenseSyncLogQuery()));

        MeetingExpenseSyncLogQuery badStatus = new MeetingExpenseSyncLogQuery();
        badStatus.setCompanyId(1L);
        badStatus.setSyncStatus("done");
        assertMessage("交接状态不正确：DONE", () -> service.page(badStatus));

        MeetingExpenseSyncLogQuery badExpense = new MeetingExpenseSyncLogQuery();
        badExpense.setCompanyId(1L);
        badExpense.setExpenseId(0L);
        assertMessage("会议费用ID格式不正确", () -> service.page(badExpense));

        MeetingExpenseSyncLogQuery query = new MeetingExpenseSyncLogQuery();
        query.setCompanyId(1L);
        query.setExpenseId(100L);
        query.setSyncStatus("failed");
        query.setKeyword(" 超时 ");
        Page<MeetingExpenseSyncLog> source = new Page<>(1, 10, 1);
        MeetingExpenseSyncLog log = logEntity(500L, 1L, 100L, MeetingMinutesConstants.SYNC_STATUS_FAILED);
        log.setResultMessage("GAD-10 超时");
        source.setRecords(List.of(log));
        when(syncLogMapper.selectPage(any(Page.class), any())).thenReturn(source);

        var result = service.page(query);

        assertEquals(1, result.getTotal());
        MeetingExpenseSyncLogVO vo = result.getRecords().get(0);
        assertEquals("500", vo.getId());
        assertEquals("FAILED", vo.getSyncStatus());
        assertEquals("GAD-10 超时", vo.getResultMessage());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<MeetingExpenseSyncLog>> captor =
                ArgumentCaptor.forClass(com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper.class);
        verify(syncLogMapper).selectPage(any(Page.class), captor.capture());
        String sqlSegment = captor.getValue().getSqlSegment();
        List<Object> params = List.copyOf(captor.getValue().getParamNameValuePairs().values());
        assertTrue(params.contains(1L));
        assertTrue(params.contains(100L));
        assertTrue(params.contains("FAILED"));
        assertTrue(sqlSegment.contains("LIKE"));

        when(syncLogMapper.selectPage(any(Page.class), any())).thenReturn(null);
        MeetingExpenseSyncLogQuery emptyQuery = new MeetingExpenseSyncLogQuery();
        emptyQuery.setCompanyId(1L);
        var empty = service.page(emptyQuery);
        assertEquals(0, empty.getTotal());
        assertTrue(empty.getRecords().isEmpty());
    }

    private static void assertMessage(String expected, org.junit.jupiter.api.function.Executable executable) {
        ServiceException ex = assertThrows(ServiceException.class, executable);
        assertEquals(expected, ex.getMessage());
    }
}
