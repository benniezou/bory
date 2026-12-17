package com.bory.gad.meeting.minutes;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.meeting.minutes.constants.MeetingMinutesConstants;
import com.bory.gad.meeting.minutes.domain.MeetingExpense;
import com.bory.gad.meeting.minutes.domain.MeetingExpenseSyncLog;
import com.bory.gad.meeting.minutes.mapper.MeetingExpenseMapper;
import com.bory.gad.meeting.minutes.mapper.MeetingExpenseSyncLogMapper;
import com.bory.gad.meeting.minutes.service.impl.MeetingExpenseSyncTxService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.util.Collection;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 会议费用归集交接写事务守卫（05.7 #8）：交接记录 + 费用归集状态双 CAS 联动、审计与幂等键同事务；
 * 首次触发 attempt=1 / 重试复用同一记录 attempt+1 / 成功回写绑定目标记录 / 失败可重试 / 冲销保留 gad10_expense_id；
 * 任一步 0 行 → 409，均不写审计/幂等。
 */
class MeetingExpenseSyncTxGuardTest extends MinutesGuardTestBase {

    private static final String BIZ_SYNC = MeetingMinutesConstants.BIZ_SYNC;

    private static final String BIZ_EXPENSE = MeetingMinutesConstants.BIZ_EXPENSE;

    private MeetingExpenseSyncLogMapper syncLogMapper;

    private MeetingExpenseMapper expenseMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private MeetingExpenseSyncTxService txService;

    @BeforeEach
    void setUp() {
        syncLogMapper = mock(MeetingExpenseSyncLogMapper.class);
        expenseMapper = mock(MeetingExpenseMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        txService = new MeetingExpenseSyncTxService(syncLogMapper, expenseMapper, auditTrail, idempotencyGuard);
        when(syncLogMapper.insert(any(MeetingExpenseSyncLog.class))).thenAnswer(invocation -> {
            invocation.<MeetingExpenseSyncLog>getArgument(0).setId(500L);
            return 1;
        });
        when(syncLogMapper.update(isNull(), any())).thenReturn(1);
        when(expenseMapper.update(isNull(), any())).thenReturn(1);
    }

    private MeetingExpense expense(String collectStatus, Long gad10ExpenseId) {
        MeetingExpense entity = new MeetingExpense();
        entity.setId(100L);
        entity.setCompanyId(1L);
        entity.setExpenseNo("GAD-ME000001");
        entity.setMeetingId(10L);
        entity.setExpenseType("VENUE");
        entity.setAmount(new java.math.BigDecimal("2001.00"));
        entity.setCurrencyCode("CNY");
        entity.setRegistrationStatus(MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED);
        entity.setGad10CollectStatus(collectStatus);
        entity.setGad10ExpenseId(gad10ExpenseId);
        return entity;
    }

    private MeetingExpenseSyncLog newLog(String syncStatus, Integer attemptCount) {
        MeetingExpenseSyncLog log = new MeetingExpenseSyncLog();
        log.setCompanyId(1L);
        log.setExpenseId(100L);
        log.setSyncKey("GAD-MEETING-EXPENSE-100");
        log.setTargetModule("GAD-10");
        log.setPayloadSnapshot("{}");
        log.setSyncStatus(syncStatus);
        log.setAttemptCount(attemptCount);
        return log;
    }

    private MeetingExpenseSyncLog currentLog(String syncStatus, Integer attemptCount) {
        MeetingExpenseSyncLog log = newLog(syncStatus, attemptCount);
        log.setId(500L);
        return log;
    }

    @SuppressWarnings("unchecked")
    private LambdaUpdateWrapper<MeetingExpenseSyncLog> captureLogUpdate() {
        ArgumentCaptor<Wrapper<MeetingExpenseSyncLog>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(syncLogMapper).update(isNull(), captor.capture());
        return (LambdaUpdateWrapper<MeetingExpenseSyncLog>) captor.getValue();
    }

    @SuppressWarnings("unchecked")
    private LambdaUpdateWrapper<MeetingExpense> captureExpenseUpdate() {
        ArgumentCaptor<Wrapper<MeetingExpense>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(expenseMapper).update(isNull(), captor.capture());
        return (LambdaUpdateWrapper<MeetingExpense>) captor.getValue();
    }

    private static boolean paramsContain(LambdaUpdateWrapper<?> wrapper, Object expected) {
        Collection<Object> values = wrapper.getParamNameValuePairs().values();
        return values.stream().anyMatch(value -> Objects.equals(expected, value));
    }

    private static boolean hasCollectInClause(LambdaUpdateWrapper<MeetingExpense> wrapper) {
        return wrapper.getTargetSql().contains("gad10_collect_status IN");
    }

    // ------------------------------------------------------------ triggerNew

    @Test
    void triggerNew_insertsPendingLogTransitionsExpenseAuditsAndRecordsIdempotency() {
        MeetingExpenseSyncLog log = newLog(MeetingMinutesConstants.SYNC_STATUS_PENDING, null);
        MeetingExpense expense = expense(MeetingMinutesConstants.COLLECT_FAILED, null);

        Long result = txService.triggerNew(log, expense, operator, "key", "fp");

        assertEquals(500L, result);
        assertEquals(1, log.getAttemptCount());
        assertNotNull(log.getLastAttemptAt());
        assertNotNull(log.getCreatedAt());
        assertNotNull(log.getUpdatedAt());
        assertEquals(500L, log.getId());
        verify(syncLogMapper).insert(log);

        LambdaUpdateWrapper<MeetingExpense> wrapper = captureExpenseUpdate();
        String setSql = wrapper.getSqlSet();
        assertTrue(setSql.contains("gad10_collect_status"));
        assertTrue(setSql.contains("updated_at"));
        String whereSql = wrapper.getTargetSql();
        assertTrue(whereSql.contains("registration_status"));
        assertTrue(whereSql.contains("company_id"));
        assertTrue(hasCollectInClause(wrapper));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.COLLECT_PENDING));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED));
        assertTrue(paramsContain(wrapper, MeetingMinutesConstants.COLLECT_FAILED));
        assertTrue(paramsContain(wrapper, 100L));
        assertTrue(paramsContain(wrapper, 1L));

        verify(auditTrail).logStatus(1L, BIZ_EXPENSE, 100L, StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.COLLECT_FAILED, MeetingMinutesConstants.COLLECT_PENDING,
                MeetingMinutesConstants.ACTION_COLLECT_TRIGGER, operator,
                MeetingMinutesConstants.DEFAULT_EXPENSE_COLLECT_TRIGGER_REASON);
        verify(idempotencyGuard).record(BIZ_SYNC, "key", "fp", 500L, 1L, 2L);
    }

    @Test
    void triggerNew_duplicateSyncKeyThrowsWithoutUpdatingExpenseAuditOrIdempotency() {
        when(syncLogMapper.insert(any(MeetingExpenseSyncLog.class))).thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.triggerNew(newLog(MeetingMinutesConstants.SYNC_STATUS_PENDING, null),
                        expense(MeetingMinutesConstants.COLLECT_PENDING, null), operator, "key", "fp"));

        assertEquals("费用归集交接记录已存在，请刷新后重试", ex.getMessage());
        verify(expenseMapper, never()).update(any(), any());
        verifyNoInteractions(auditTrail);
        verifyNoInteractions(idempotencyGuard);
    }

    @Test
    void triggerNew_expenseConflictThrows409WithoutAuditOrIdempotency() {
        when(expenseMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.triggerNew(newLog(MeetingMinutesConstants.SYNC_STATUS_PENDING, null),
                        expense(MeetingMinutesConstants.COLLECT_PENDING, null), operator, "key", "fp"));

        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        assertEquals("GAD会议费用登记已被他人修改或删除，请刷新后重试", ex.getMessage());
        verifyNoInteractions(auditTrail);
        verifyNoInteractions(idempotencyGuard);
    }

    // ------------------------------------------------------------ retry

    @Test
    void retry_incrementsAttemptResetsLogAndExpenseToPendingAuditsAndRecordsIdempotency() {
        MeetingExpenseSyncLog log = currentLog(MeetingMinutesConstants.SYNC_STATUS_FAILED, 2);
        MeetingExpense expense = expense(MeetingMinutesConstants.COLLECT_FAILED, null);

        txService.retry(log, expense, null, operator, "key", "fp");

        LambdaUpdateWrapper<MeetingExpenseSyncLog> logWrapper = captureLogUpdate();
        String logSetSql = logWrapper.getSqlSet();
        logWrapper.getTargetSql();
        assertTrue(logSetSql.contains("sync_status"));
        assertTrue(logSetSql.contains("attempt_count"));
        assertTrue(logSetSql.contains("last_attempt_at"));
        assertTrue(logSetSql.contains("result_message"));
        assertTrue(logSetSql.contains("updated_at"));
        String logWhereSql = logWrapper.getTargetSql();
        assertTrue(logWhereSql.contains("company_id"));
        assertTrue(logWhereSql.contains("sync_status"));
        assertTrue(paramsContain(logWrapper, MeetingMinutesConstants.SYNC_STATUS_PENDING));
        assertTrue(paramsContain(logWrapper, 3));
        assertTrue(paramsContain(logWrapper, MeetingMinutesConstants.SYNC_STATUS_FAILED));
        assertTrue(paramsContain(logWrapper, 500L));
        assertTrue(paramsContain(logWrapper, 1L));
        assertTrue(paramsContain(logWrapper, null));

        LambdaUpdateWrapper<MeetingExpense> expenseWrapper = captureExpenseUpdate();
        assertTrue(expenseWrapper.getSqlSet().contains("gad10_collect_status"));
        assertTrue(hasCollectInClause(expenseWrapper));
        assertTrue(paramsContain(expenseWrapper, MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED));
        assertTrue(paramsContain(expenseWrapper, MeetingMinutesConstants.COLLECT_FAILED));

        verify(auditTrail).logStatus(1L, BIZ_EXPENSE, 100L, StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.COLLECT_FAILED, MeetingMinutesConstants.COLLECT_PENDING,
                MeetingMinutesConstants.ACTION_COLLECT_RETRY, operator, "重新发起会议费用归集（第3次）");
        verify(idempotencyGuard).record(BIZ_SYNC, "key", "fp", 500L, 1L, 2L);
    }

    @Test
    void retry_usesExplicitReasonAndTreatsNullAttemptAsZero() {
        MeetingExpenseSyncLog log = currentLog(MeetingMinutesConstants.SYNC_STATUS_PENDING, null);
        MeetingExpense expense = expense(MeetingMinutesConstants.COLLECT_PENDING, null);

        txService.retry(log, expense, "人工重试", operator, "key", "fp");

        LambdaUpdateWrapper<MeetingExpenseSyncLog> logWrapper = captureLogUpdate();
        assertTrue(paramsContain(logWrapper, 1));
        verify(auditTrail).logStatus(1L, BIZ_EXPENSE, 100L, StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.COLLECT_PENDING, MeetingMinutesConstants.COLLECT_PENDING,
                MeetingMinutesConstants.ACTION_COLLECT_RETRY, operator, "人工重试");
        verify(idempotencyGuard).record(BIZ_SYNC, "key", "fp", 500L, 1L, 2L);
    }

    @Test
    void retry_logConflictThrows409AndSkipsExpenseAuditAndIdempotency() {
        when(syncLogMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.retry(currentLog(MeetingMinutesConstants.SYNC_STATUS_FAILED, 1),
                        expense(MeetingMinutesConstants.COLLECT_FAILED, null), null, operator, "key", "fp"));

        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        assertEquals("GAD会议费用归集交接记录已被他人修改或删除，请刷新后重试", ex.getMessage());
        verify(expenseMapper, never()).update(any(), any());
        verifyNoInteractions(auditTrail);
        verifyNoInteractions(idempotencyGuard);
    }

    @Test
    void retry_expenseConflictThrows409WithoutAuditOrIdempotency() {
        when(expenseMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.retry(currentLog(MeetingMinutesConstants.SYNC_STATUS_FAILED, 1),
                        expense(MeetingMinutesConstants.COLLECT_FAILED, null), null, operator, "key", "fp"));

        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        assertEquals("GAD会议费用登记已被他人修改或删除，请刷新后重试", ex.getMessage());
        verify(syncLogMapper, times(1)).update(isNull(), any());
        verifyNoInteractions(auditTrail);
        verifyNoInteractions(idempotencyGuard);
    }

    // ------------------------------------------------------------ markSuccess

    @Test
    void markSuccess_updatesLogAndExpenseWithTargetRecordAuditsAndRecordsIdempotency() {
        MeetingExpenseSyncLog log = currentLog(MeetingMinutesConstants.SYNC_STATUS_PENDING, 1);
        MeetingExpense expense = expense(MeetingMinutesConstants.COLLECT_PENDING, null);

        txService.markSuccess(log, expense, 901L, null, operator, "key", "fp");

        LambdaUpdateWrapper<MeetingExpenseSyncLog> logWrapper = captureLogUpdate();
        String logSetSql = logWrapper.getSqlSet();
        logWrapper.getTargetSql();
        assertTrue(logSetSql.contains("sync_status"));
        assertTrue(logSetSql.contains("target_record_id"));
        assertTrue(logSetSql.contains("result_message"));
        assertTrue(logSetSql.contains("last_attempt_at"));
        assertTrue(logSetSql.contains("updated_at"));
        assertTrue(paramsContain(logWrapper, MeetingMinutesConstants.SYNC_STATUS_SUCCESS));
        assertTrue(paramsContain(logWrapper, 901L));
        assertTrue(paramsContain(logWrapper, MeetingMinutesConstants.SYNC_STATUS_PENDING));
        assertTrue(paramsContain(logWrapper, 500L));
        assertTrue(paramsContain(logWrapper, 1L));

        LambdaUpdateWrapper<MeetingExpense> expenseWrapper = captureExpenseUpdate();
        String expenseSetSql = expenseWrapper.getSqlSet();
        assertTrue(expenseSetSql.contains("gad10_collect_status"));
        assertTrue(expenseSetSql.contains("gad10_expense_id"));
        assertTrue(expenseSetSql.contains("gad10_synced_at"));
        assertTrue(expenseSetSql.contains("updated_at"));
        assertTrue(hasCollectInClause(expenseWrapper));
        assertTrue(paramsContain(expenseWrapper, MeetingMinutesConstants.COLLECT_SYNCED));
        assertTrue(paramsContain(expenseWrapper, 901L));

        verify(auditTrail).logStatus(1L, BIZ_EXPENSE, 100L, StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.COLLECT_PENDING, MeetingMinutesConstants.COLLECT_SYNCED,
                MeetingMinutesConstants.ACTION_COLLECT_SUCCESS, operator,
                MeetingMinutesConstants.DEFAULT_EXPENSE_COLLECT_SUCCESS_REASON + "：901");
        verify(idempotencyGuard).record(BIZ_SYNC, "key", "fp", 500L, 1L, 2L);
    }

    @Test
    void markSuccess_prefersExplicitResultMessageAndTruncatesLongMessage() {
        String longMessage = "M".repeat(600);
        txService.markSuccess(currentLog(MeetingMinutesConstants.SYNC_STATUS_PENDING, 1),
                expense(MeetingMinutesConstants.COLLECT_PENDING, null), 901L, longMessage,
                operator, "key", "fp");

        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), reasonCaptor.capture());
        assertEquals(MeetingMinutesConstants.STATUS_LOG_REASON_MAX_LEN, reasonCaptor.getValue().length());
    }

    @Test
    void markSuccess_logConflictAndExpenseConflictThrow409WithoutAuditOrIdempotency() {
        when(syncLogMapper.update(isNull(), any())).thenReturn(0);
        ServiceException logConflict = assertThrows(ServiceException.class,
                () -> txService.markSuccess(currentLog(MeetingMinutesConstants.SYNC_STATUS_PENDING, 1),
                        expense(MeetingMinutesConstants.COLLECT_PENDING, null), 901L, null, operator, "key", "fp"));
        assertEquals(HttpStatus.CONFLICT, logConflict.getCode());
        verify(expenseMapper, never()).update(any(), any());

        when(syncLogMapper.update(isNull(), any())).thenReturn(1);
        when(expenseMapper.update(isNull(), any())).thenReturn(0);
        ServiceException expenseConflict = assertThrows(ServiceException.class,
                () -> txService.markSuccess(currentLog(MeetingMinutesConstants.SYNC_STATUS_PENDING, 1),
                        expense(MeetingMinutesConstants.COLLECT_PENDING, null), 901L, null, operator, "key", "fp"));
        assertEquals(HttpStatus.CONFLICT, expenseConflict.getCode());
        assertEquals("GAD会议费用登记已被他人修改或删除，请刷新后重试", expenseConflict.getMessage());
        verifyNoInteractions(auditTrail);
        verifyNoInteractions(idempotencyGuard);
    }

    // ------------------------------------------------------------ markFailed

    @Test
    void markFailed_updatesLogAndExpenseToFailedAuditsAndRecordsIdempotency() {
        MeetingExpenseSyncLog log = currentLog(MeetingMinutesConstants.SYNC_STATUS_PENDING, 1);
        MeetingExpense expense = expense(MeetingMinutesConstants.COLLECT_PENDING, null);

        txService.markFailed(log, expense, "GAD-10 接口超时", operator, "key", "fp");

        LambdaUpdateWrapper<MeetingExpenseSyncLog> logWrapper = captureLogUpdate();
        String logSetSql = logWrapper.getSqlSet();
        logWrapper.getTargetSql();
        assertTrue(logSetSql.contains("sync_status"));
        assertTrue(logSetSql.contains("result_message"));
        assertTrue(logSetSql.contains("last_attempt_at"));
        assertTrue(logSetSql.contains("updated_at"));
        assertTrue(paramsContain(logWrapper, MeetingMinutesConstants.SYNC_STATUS_FAILED));
        assertTrue(paramsContain(logWrapper, "GAD-10 接口超时"));
        assertTrue(paramsContain(logWrapper, MeetingMinutesConstants.SYNC_STATUS_PENDING));

        LambdaUpdateWrapper<MeetingExpense> expenseWrapper = captureExpenseUpdate();
        assertTrue(expenseWrapper.getSqlSet().contains("gad10_collect_status"));
        assertTrue(hasCollectInClause(expenseWrapper));
        assertTrue(paramsContain(expenseWrapper, MeetingMinutesConstants.COLLECT_FAILED));
        assertTrue(paramsContain(expenseWrapper, MeetingMinutesConstants.COLLECT_PENDING));

        verify(auditTrail).logStatus(1L, BIZ_EXPENSE, 100L, StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.COLLECT_PENDING, MeetingMinutesConstants.COLLECT_FAILED,
                MeetingMinutesConstants.ACTION_COLLECT_FAIL, operator, "GAD-10 接口超时");
        verify(idempotencyGuard).record(BIZ_SYNC, "key", "fp", 500L, 1L, 2L);
    }

    @Test
    void markFailed_truncatesLongMessageAndConflictsThrow409WithoutAuditOrIdempotency() {
        String longMessage = "F".repeat(600);
        txService.markFailed(currentLog(MeetingMinutesConstants.SYNC_STATUS_PENDING, 1),
                expense(MeetingMinutesConstants.COLLECT_PENDING, null), longMessage, operator, "key", "fp");
        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), reasonCaptor.capture());
        assertEquals(MeetingMinutesConstants.STATUS_LOG_REASON_MAX_LEN, reasonCaptor.getValue().length());

        when(syncLogMapper.update(isNull(), any())).thenReturn(0);
        ServiceException logConflict = assertThrows(ServiceException.class,
                () -> txService.markFailed(currentLog(MeetingMinutesConstants.SYNC_STATUS_PENDING, 1),
                        expense(MeetingMinutesConstants.COLLECT_PENDING, null), "失败", operator, "key2", "fp2"));
        assertEquals(HttpStatus.CONFLICT, logConflict.getCode());

        when(syncLogMapper.update(isNull(), any())).thenReturn(1);
        when(expenseMapper.update(isNull(), any())).thenReturn(0);
        ServiceException expenseConflict = assertThrows(ServiceException.class,
                () -> txService.markFailed(currentLog(MeetingMinutesConstants.SYNC_STATUS_PENDING, 1),
                        expense(MeetingMinutesConstants.COLLECT_PENDING, null), "失败", operator, "key2", "fp2"));
        assertEquals(HttpStatus.CONFLICT, expenseConflict.getCode());
        verify(idempotencyGuard, never()).record(BIZ_SYNC, "key2", "fp2", 500L, 1L, 2L);
    }

    // ------------------------------------------------------------ reverse

    @Test
    void reverse_marksSuccessLogReversedAndExpenseReversedKeepingGad10Reference() {
        MeetingExpenseSyncLog log = currentLog(MeetingMinutesConstants.SYNC_STATUS_SUCCESS, 1);
        MeetingExpense expense = expense(MeetingMinutesConstants.COLLECT_SYNCED, 901L);

        txService.reverse(log, expense, "会议取消需冲销", operator, "key", "fp");

        LambdaUpdateWrapper<MeetingExpenseSyncLog> logWrapper = captureLogUpdate();
        String logSetSql = logWrapper.getSqlSet();
        logWrapper.getTargetSql();
        assertTrue(logSetSql.contains("sync_status"));
        assertTrue(logSetSql.contains("result_message"));
        assertTrue(logSetSql.contains("updated_at"));
        assertTrue(paramsContain(logWrapper, MeetingMinutesConstants.SYNC_STATUS_REVERSED));
        assertTrue(paramsContain(logWrapper, "冲销：会议取消需冲销"));
        assertTrue(paramsContain(logWrapper, MeetingMinutesConstants.SYNC_STATUS_SUCCESS));
        assertTrue(paramsContain(logWrapper, 500L));
        assertTrue(paramsContain(logWrapper, 1L));

        LambdaUpdateWrapper<MeetingExpense> expenseWrapper = captureExpenseUpdate();
        String expenseSetSql = expenseWrapper.getSqlSet();
        assertTrue(expenseSetSql.contains("gad10_collect_status"));
        assertTrue(expenseSetSql.contains("updated_at"));
        assertTrue(expenseSetSql.indexOf("gad10_expense_id") < 0);
        assertTrue(expenseSetSql.indexOf("gad10_synced_at") < 0);
        String expenseWhereSql = expenseWrapper.getTargetSql();
        assertTrue(expenseWhereSql.contains("registration_status"));
        assertTrue(expenseWhereSql.contains("gad10_collect_status"));
        assertTrue(paramsContain(expenseWrapper, MeetingMinutesConstants.COLLECT_REVERSED));
        assertTrue(paramsContain(expenseWrapper, MeetingMinutesConstants.EXPENSE_STATUS_CONFIRMED));
        assertTrue(paramsContain(expenseWrapper, MeetingMinutesConstants.COLLECT_SYNCED));

        verify(auditTrail).logStatus(1L, BIZ_EXPENSE, 100L, StatusLog.DIM_BUSINESS,
                MeetingMinutesConstants.COLLECT_SYNCED, MeetingMinutesConstants.COLLECT_REVERSED,
                MeetingMinutesConstants.ACTION_COLLECT_REVERSE, operator, "会议取消需冲销");
        verify(idempotencyGuard).record(BIZ_SYNC, "key", "fp", 500L, 1L, 2L);
    }

    @Test
    void reverse_truncatesAuditReasonAndConflictsThrow409WithoutAuditOrIdempotency() {
        String longReason = "S".repeat(600);
        txService.reverse(currentLog(MeetingMinutesConstants.SYNC_STATUS_SUCCESS, 1),
                expense(MeetingMinutesConstants.COLLECT_SYNCED, 901L), longReason, operator, "key", "fp");
        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(auditTrail).logStatus(any(), any(), any(), any(), any(), any(), any(), any(), reasonCaptor.capture());
        assertEquals(MeetingMinutesConstants.STATUS_LOG_REASON_MAX_LEN, reasonCaptor.getValue().length());

        when(syncLogMapper.update(isNull(), any())).thenReturn(0);
        ServiceException logConflict = assertThrows(ServiceException.class,
                () -> txService.reverse(currentLog(MeetingMinutesConstants.SYNC_STATUS_SUCCESS, 1),
                        expense(MeetingMinutesConstants.COLLECT_SYNCED, 901L), "冲销", operator, "key2", "fp2"));
        assertEquals(HttpStatus.CONFLICT, logConflict.getCode());
        assertEquals("GAD会议费用归集交接记录已被他人修改或删除，请刷新后重试", logConflict.getMessage());

        when(syncLogMapper.update(isNull(), any())).thenReturn(1);
        when(expenseMapper.update(isNull(), any())).thenReturn(0);
        ServiceException expenseConflict = assertThrows(ServiceException.class,
                () -> txService.reverse(currentLog(MeetingMinutesConstants.SYNC_STATUS_SUCCESS, 1),
                        expense(MeetingMinutesConstants.COLLECT_SYNCED, 901L), "冲销", operator, "key2", "fp2"));
        assertEquals(HttpStatus.CONFLICT, expenseConflict.getCode());
        verify(idempotencyGuard, never()).record(BIZ_SYNC, "key2", "fp2", 500L, 1L, 2L);
    }

    // ------------------------------------------------------------ 重试次数递增细节

    @Test
    void retry_incrementsAttemptFromFourToFiveAndClearsResultMessageInWrapper() {
        MeetingExpenseSyncLog log = currentLog(MeetingMinutesConstants.SYNC_STATUS_FAILED, 4);
        MeetingExpense expense = expense(MeetingMinutesConstants.COLLECT_FAILED, null);

        txService.retry(log, expense, null, operator, "key", "fp");

        LambdaUpdateWrapper<MeetingExpenseSyncLog> wrapper = captureLogUpdate();
        Collection<Object> values = wrapper.getParamNameValuePairs().values();
        assertTrue(values.contains(5));
        assertTrue(values.contains(null));
        assertNull(log.getResultMessage());
    }
}
