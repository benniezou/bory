package com.bory.gad.canteen.finance;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.service.ICanteenBusinessHistoryService;
import com.bory.gad.canteen.finance.constants.CanteenFinanceConstants;
import com.bory.gad.canteen.finance.domain.CanteenExpense;
import com.bory.gad.canteen.finance.domain.CanteenExpenseSyncLog;
import com.bory.gad.canteen.finance.dto.CanteenExpenseSyncCollectRequest;
import com.bory.gad.canteen.finance.dto.CanteenExpenseSyncFailRequest;
import com.bory.gad.canteen.finance.dto.CanteenExpenseSyncLogQuery;
import com.bory.gad.canteen.finance.dto.CanteenExpenseSyncReverseRequest;
import com.bory.gad.canteen.finance.dto.CanteenExpenseSyncSuccessRequest;
import com.bory.gad.canteen.finance.mapper.CanteenExpenseMapper;
import com.bory.gad.canteen.finance.mapper.CanteenExpenseSyncLogMapper;
import com.bory.gad.canteen.finance.service.impl.CanteenExpenseSyncServiceImpl;
import com.bory.gad.canteen.finance.service.impl.CanteenExpenseSyncTxService;
import com.bory.gad.canteen.finance.vo.CanteenExpenseSyncCheckVO;
import com.bory.gad.canteen.finance.vo.CanteenExpenseSyncLogVO;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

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
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * GAD-07 7C 餐厅费用归集交接守卫（GAD-10 交接协议，不调用 GAD-10）：
 * sync_key 固定 GAD-CANTEEN-EXPENSE-{expenseId}（同公司唯一）、target_module=GAD-10、载荷快照非空 JSON；
 * 仅费用 CONFIRMED 且归集 PENDING/FAILED 可发起；无交接记录新建 PENDING（attempt=1），已有 PENDING/FAILED 复用并
 * attempt+1 刷新载荷，SUCCESS/REVERSED 拒绝且冲销后禁止再次发起；mark-success 必填目标记录、默认结果 SUCCESS、
 * 同目标幂等/异目标拒绝、联动费用 SYNCED + gad10_expense_id + gad10_synced_at；mark-failed 必填结果并联动 FAILED；
 * reverse 仅 SUCCESS/SYNCED → REVERSED，结果说明记“冲销：原因”，费用更新 SET 不包含 gad10_expense_id/gad10_synced_at；
 * check 只读对账返回差异；业务历史（EXPENSE/STATUS_CHANGE）+审计（GAD_CANTEEN_EXPENSE）+幂等重放+CAS 冲突。
 */
@SuppressWarnings({"rawtypes", "unchecked"})
class CanteenExpenseSyncGuardTest extends CanteenFinanceGuardTestBase {

    private CanteenExpenseSyncLogMapper syncLogMapper;

    private CanteenExpenseMapper expenseMapper;

    private ICanteenBusinessHistoryService businessHistoryService;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private CanteenExpenseSyncServiceImpl service;

    @BeforeEach
    void setUp() {
        syncLogMapper = mock(CanteenExpenseSyncLogMapper.class);
        expenseMapper = mock(CanteenExpenseMapper.class);
        businessHistoryService = mock(ICanteenBusinessHistoryService.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);

        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.requireKey("k2")).thenReturn("k2");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(syncLogMapper.insert(any(CanteenExpenseSyncLog.class))).thenAnswer(invocation -> {
            CanteenExpenseSyncLog entity = invocation.getArgument(0);
            entity.setId(6001L);
            return 1;
        });
        when(syncLogMapper.update(isNull(), any())).thenReturn(1);
        when(syncLogMapper.selectList(any())).thenReturn(List.of());
        when(expenseMapper.update(isNull(), any())).thenReturn(1);
        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CONFIRMED", "PENDING", null));

        CanteenExpenseSyncTxService realTx = new CanteenExpenseSyncTxService(syncLogMapper,
                expenseMapper, businessHistoryService, auditTrail, idempotencyGuard);
        service = new CanteenExpenseSyncServiceImpl(realTx, syncLogMapper, expenseMapper,
                idempotencyGuard, companyScopeResolver);
    }

    private static CanteenExpense expense(long id, long companyId, String status, String collectStatus,
                                          Long gad10ExpenseId) {
        CanteenExpense expense = new CanteenExpense();
        expense.setId(id);
        expense.setCompanyId(companyId);
        expense.setExpenseNo("GAD-CEX000001");
        expense.setCanteenId(3001L);
        expense.setExpenseType("UTILITY");
        expense.setExpenseDate(LocalDate.of(2026, 6, 15));
        expense.setExpenseDescription("6月电费");
        expense.setSupplierId(5001L);
        expense.setQuantity(new BigDecimal("2.0000"));
        expense.setUnitPrice(new BigDecimal("10.0000"));
        expense.setExpenseAmount(new BigDecimal("1200.00"));
        expense.setCurrencyCode("CNY");
        expense.setStatus(status);
        expense.setConfirmedBy("CONFIRMED".equals(status) ? 7L : null);
        expense.setConfirmedAt("CONFIRMED".equals(status)
                ? LocalDateTime.of(2026, 6, 16, 10, 0) : null);
        expense.setGad10CollectStatus(collectStatus);
        expense.setGad10ExpenseId(gad10ExpenseId);
        expense.setGad10SyncedAt("SYNCED".equals(collectStatus)
                ? LocalDateTime.of(2026, 6, 16, 11, 0) : null);
        expense.setRemark("备注");
        expense.setCreatedBy(7L);
        expense.setCreatedAt(LocalDateTime.of(2026, 6, 15, 9, 0));
        expense.setUpdatedAt(LocalDateTime.of(2026, 6, 16, 11, 0));
        return expense;
    }

    private static CanteenExpenseSyncLog syncLog(long id, long companyId, long expenseId, String syncStatus,
                                                 Long targetRecordId, int attemptCount) {
        CanteenExpenseSyncLog log = new CanteenExpenseSyncLog();
        log.setId(id);
        log.setCompanyId(companyId);
        log.setSourceType(CanteenFinanceConstants.SOURCE_CANTEEN_EXPENSE);
        log.setSourceId(expenseId);
        log.setSyncKey(CanteenFinanceConstants.SYNC_KEY_PREFIX + expenseId);
        log.setTargetModule(CanteenFinanceConstants.SYNC_TARGET_MODULE);
        log.setTargetRecordId(targetRecordId);
        log.setPayloadSnapshot("{\"expenseId\":\"" + expenseId + "\"}");
        log.setSyncStatus(syncStatus);
        log.setAttemptCount(attemptCount);
        log.setLastAttemptAt(LocalDateTime.of(2026, 1, 1, 9, 0));
        log.setResultMessage(null);
        log.setCreatedAt(LocalDateTime.of(2026, 1, 1, 9, 0));
        log.setUpdatedAt(LocalDateTime.of(2026, 1, 2, 9, 0));
        return log;
    }

    private static CanteenExpenseSyncCollectRequest collectRequest(Long expenseId) {
        CanteenExpenseSyncCollectRequest request = new CanteenExpenseSyncCollectRequest();
        request.setCompanyId(1L);
        request.setExpenseId(expenseId);
        return request;
    }

    private static CanteenExpenseSyncSuccessRequest successRequest(Long targetRecordId, String message) {
        CanteenExpenseSyncSuccessRequest request = new CanteenExpenseSyncSuccessRequest();
        request.setTargetRecordId(targetRecordId);
        request.setResultMessage(message);
        return request;
    }

    private static CanteenExpenseSyncFailRequest failRequest(String message) {
        CanteenExpenseSyncFailRequest request = new CanteenExpenseSyncFailRequest();
        request.setResultMessage(message);
        return request;
    }

    private static CanteenExpenseSyncReverseRequest reverseRequest(String reason) {
        CanteenExpenseSyncReverseRequest request = new CanteenExpenseSyncReverseRequest();
        request.setReason(reason);
        return request;
    }

    private static boolean hasParam(LambdaUpdateWrapper wrapper, Object value) {
        return wrapper.getParamNameValuePairs().containsValue(value);
    }

    private static boolean hasCollectionParam(LambdaUpdateWrapper wrapper, String element) {
        for (Object value : wrapper.getParamNameValuePairs().values()) {
            if (value instanceof java.util.Collection<?> collection && collection.contains(element)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasStringParamContaining(LambdaUpdateWrapper wrapper, String... fragments) {
        for (Object value : wrapper.getParamNameValuePairs().values()) {
            if (value instanceof String text) {
                boolean all = true;
                for (String fragment : fragments) {
                    if (!text.contains(fragment)) {
                        all = false;
                        break;
                    }
                }
                if (all) {
                    return true;
                }
            }
        }
        return false;
    }

    @Test
    void collect_createsPendingLogWithPayloadAndWritesHistoryAudit() {
        String id = service.collect(collectRequest(2001L), "k");
        assertEquals("6001", id);
        verify(companyScopeResolver).assertWritable(2L, 1L);

        ArgumentCaptor<CanteenExpenseSyncLog> logCaptor = ArgumentCaptor.forClass(CanteenExpenseSyncLog.class);
        verify(syncLogMapper).insert(logCaptor.capture());
        CanteenExpenseSyncLog saved = logCaptor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("CANTEEN_EXPENSE", saved.getSourceType());
        assertEquals(2001L, saved.getSourceId());
        assertEquals("GAD-CANTEEN-EXPENSE-2001", saved.getSyncKey());
        assertEquals("GAD-10", saved.getTargetModule());
        assertEquals("PENDING", saved.getSyncStatus());
        assertEquals(1, saved.getAttemptCount());
        assertNull(saved.getTargetRecordId());
        assertNull(saved.getResultMessage());
        assertNotNull(saved.getLastAttemptAt());
        assertNotNull(saved.getCreatedAt());
        assertNotNull(saved.getUpdatedAt());
        String payload = saved.getPayloadSnapshot();
        assertNotNull(payload);
        assertTrue(payload.contains("\"companyId\":\"1\""));
        assertTrue(payload.contains("\"expenseId\":\"2001\""));
        assertTrue(payload.contains("\"expenseNo\":\"GAD-CEX000001\""));
        assertTrue(payload.contains("\"canteenId\":\"3001\""));
        assertTrue(payload.contains("\"expenseType\":\"UTILITY\""));
        assertTrue(payload.contains("\"expenseDate\":\"2026-06-15\""));
        assertTrue(payload.contains("\"expenseAmount\":\"1200.00\""));
        assertTrue(payload.contains("\"expenseStatus\":\"CONFIRMED\""));
        assertTrue(payload.contains("\"confirmedBy\":\"7\""));
        assertTrue(payload.contains("\"confirmedAt\":\"2026-06-16 10:00:00\""));
        assertFalse(payload.contains("gad10CollectStatus"));
        assertFalse(payload.contains("gad10ExpenseId"));

        ArgumentCaptor<LambdaUpdateWrapper> expenseWrapperCaptor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(expenseMapper).update(isNull(), expenseWrapperCaptor.capture());
        LambdaUpdateWrapper expenseWrapper = expenseWrapperCaptor.getValue();
        String expenseSqlSet = expenseWrapper.getSqlSet();
        expenseWrapper.getTargetSql();
        assertTrue(expenseSqlSet.contains("gad10_collect_status"));
        assertTrue(expenseSqlSet.contains("updated_at"));
        assertFalse(expenseSqlSet.contains("gad10_expense_id"));
        assertTrue(hasParam(expenseWrapper, "PENDING"));
        assertTrue(hasParam(expenseWrapper, "CONFIRMED"));
        assertTrue(hasParam(expenseWrapper, "FAILED"));

        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(CanteenBaseConstants.HISTORY_EXPENSE), eq(2001L),
                eq(CanteenBaseConstants.HISTORY_CHANGE_STATUS), beforeCaptor.capture(), afterCaptor.capture(),
                eq(CanteenFinanceConstants.DEFAULT_SYNC_COLLECT_REASON), eq(2L));
        assertTrue(beforeCaptor.getValue().contains("\"gad10CollectStatus\":\"PENDING\""));
        assertTrue(afterCaptor.getValue().contains("\"gad10CollectStatus\":\"PENDING\""));
        verify(auditTrail).logStatus(eq(1L), eq(CanteenFinanceConstants.BIZ_EXPENSE), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("PENDING"), eq("PENDING"),
                eq(CanteenFinanceConstants.ACTION_SYNC_COLLECT), eq(operator),
                eq(CanteenFinanceConstants.DEFAULT_SYNC_COLLECT_REASON));
        verify(idempotencyGuard).record(eq(CanteenFinanceConstants.BIZ_EXPENSE_SYNC), eq("k"), anyString(),
                eq(6001L), eq(1L), eq(2L));
    }

    @Test
    void collect_reusesRetryableLogWithAttemptIncrement() {
        when(syncLogMapper.selectList(any())).thenReturn(List.of(
                syncLog(6002L, 1L, 2001L, "PENDING", null, 1)));

        assertEquals("6002", service.collect(collectRequest(2001L), "k"));
        verify(syncLogMapper, never()).insert(any(CanteenExpenseSyncLog.class));

        ArgumentCaptor<LambdaUpdateWrapper> logWrapperCaptor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(syncLogMapper).update(isNull(), logWrapperCaptor.capture());
        LambdaUpdateWrapper logWrapper = logWrapperCaptor.getValue();
        String sqlSet = logWrapper.getSqlSet();
        assertTrue(sqlSet.contains("sync_status"));
        assertTrue(sqlSet.contains("attempt_count"));
        assertTrue(sqlSet.contains("last_attempt_at"));
        assertTrue(sqlSet.contains("result_message"));
        assertTrue(sqlSet.contains("payload_snapshot"));
        assertTrue(sqlSet.contains("updated_at"));
        assertTrue(hasParam(logWrapper, 2));
        assertTrue(hasParam(logWrapper, "PENDING"));
        assertTrue(hasStringParamContaining(logWrapper, "\"expenseId\":\"2001\"",
                "\"expenseNo\":\"GAD-CEX000001\"", "\"expenseAmount\":\"1200.00\""));
        verify(expenseMapper).update(isNull(), any());

        verify(businessHistoryService).record(eq(1L), eq(CanteenBaseConstants.HISTORY_EXPENSE), eq(2001L),
                eq(CanteenBaseConstants.HISTORY_CHANGE_STATUS), anyString(), anyString(),
                eq("重新发起餐厅费用归集交接（第2次）"), eq(2L));
        verify(auditTrail).logStatus(eq(1L), eq(CanteenFinanceConstants.BIZ_EXPENSE), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("PENDING"), eq("PENDING"),
                eq(CanteenFinanceConstants.ACTION_SYNC_COLLECT), eq(operator),
                eq("重新发起餐厅费用归集交接（第2次）"));
        verify(idempotencyGuard).record(eq(CanteenFinanceConstants.BIZ_EXPENSE_SYNC), eq("k"), anyString(),
                eq(6002L), eq(1L), eq(2L));

        clearInvocations(syncLogMapper, expenseMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(syncLogMapper.selectList(any())).thenReturn(List.of(
                syncLog(6002L, 1L, 2001L, "FAILED", null, 2)));
        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CONFIRMED", "FAILED", null));

        assertEquals("6002", service.collect(collectRequest(2001L), "k"));
        ArgumentCaptor<LambdaUpdateWrapper> retryCaptor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(syncLogMapper).update(isNull(), retryCaptor.capture());
        assertTrue(hasParam(retryCaptor.getValue(), 3));
        verify(businessHistoryService).record(eq(1L), eq(CanteenBaseConstants.HISTORY_EXPENSE), eq(2001L),
                eq(CanteenBaseConstants.HISTORY_CHANGE_STATUS), anyString(), anyString(),
                eq("重新发起餐厅费用归集交接（第3次）"), eq(2L));
        verify(auditTrail).logStatus(eq(1L), eq(CanteenFinanceConstants.BIZ_EXPENSE), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("FAILED"), eq("PENDING"),
                eq(CanteenFinanceConstants.ACTION_SYNC_COLLECT), eq(operator),
                eq("重新发起餐厅费用归集交接（第3次）"));
        verify(idempotencyGuard).record(eq(CanteenFinanceConstants.BIZ_EXPENSE_SYNC), eq("k"), anyString(),
                eq(6002L), eq(1L), eq(2L));
    }

    @Test
    void collect_guardsRequestCompanyExpenseStatusAndCollectStatus() {
        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> service.collect(null, "k")).getMessage());
        CanteenExpenseSyncCollectRequest missingCompany = collectRequest(2001L);
        missingCompany.setCompanyId(null);
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.collect(missingCompany, "k")).getMessage());
        assertEquals("费用ID不能为空", assertThrows(ServiceException.class,
                () -> service.collect(collectRequest(null), "k")).getMessage());
        assertEquals("费用ID不能为空", assertThrows(ServiceException.class,
                () -> service.collect(collectRequest(0L), "k")).getMessage());

        when(expenseMapper.selectById(2001L)).thenReturn(null);
        assertEquals("费用不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.collect(collectRequest(2001L), "k")).getMessage());
        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 2L, "CONFIRMED", "PENDING", null));
        assertEquals("费用不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.collect(collectRequest(2001L), "k")).getMessage());

        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "DRAFT", "PENDING", null));
        assertEquals("当前费用状态不允许发起费用归集：DRAFT", assertThrows(ServiceException.class,
                () -> service.collect(collectRequest(2001L), "k")).getMessage());
        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CANCELLED", "PENDING", null));
        assertEquals("当前费用状态不允许发起费用归集：CANCELLED", assertThrows(ServiceException.class,
                () -> service.collect(collectRequest(2001L), "k")).getMessage());

        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CONFIRMED", "SYNCED", 7001L));
        assertEquals("费用已归集(GAD-10 SYNCED)，禁止重复发起归集", assertThrows(ServiceException.class,
                () -> service.collect(collectRequest(2001L), "k")).getMessage());
        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CONFIRMED", "REVERSED", 7001L));
        assertEquals("费用归集已冲销，禁止再次发起归集", assertThrows(ServiceException.class,
                () -> service.collect(collectRequest(2001L), "k")).getMessage());
        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CONFIRMED", "OTHER", null));
        assertEquals("当前归集状态不允许发起归集：OTHER", assertThrows(ServiceException.class,
                () -> service.collect(collectRequest(2001L), "k")).getMessage());
        verify(syncLogMapper, never()).insert(any(CanteenExpenseSyncLog.class));

        for (String collectStatus : List.of("PENDING", "FAILED")) {
            when(expenseMapper.selectById(2001L))
                    .thenReturn(expense(2001L, 1L, "CONFIRMED", collectStatus, null));
            assertEquals("6001", service.collect(collectRequest(2001L), "k"));
        }
        verify(syncLogMapper, times(2)).insert(any(CanteenExpenseSyncLog.class));
        verify(expenseMapper, times(2)).update(isNull(), any());
    }

    @Test
    void collect_guardsExistingLogStatusesReplayCasAndDuplicateKey() {
        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CONFIRMED", "PENDING", null));

        when(syncLogMapper.selectList(any())).thenReturn(List.of(
                syncLog(6001L, 1L, 2001L, "SUCCESS", 7001L, 1)));
        assertEquals("费用归集已成功，禁止重复发起归集", assertThrows(ServiceException.class,
                () -> service.collect(collectRequest(2001L), "k")).getMessage());
        when(syncLogMapper.selectList(any())).thenReturn(List.of(
                syncLog(6001L, 1L, 2001L, "REVERSED", 7001L, 1)));
        assertEquals("费用归集已冲销，禁止再次发起归集", assertThrows(ServiceException.class,
                () -> service.collect(collectRequest(2001L), "k")).getMessage());
        when(syncLogMapper.selectList(any())).thenReturn(List.of(
                syncLog(6001L, 1L, 2001L, "OTHER", null, 1)));
        assertEquals("当前归集交接状态不允许重试：OTHER", assertThrows(ServiceException.class,
                () -> service.collect(collectRequest(2001L), "k")).getMessage());
        when(syncLogMapper.selectList(any())).thenReturn(List.of());

        clearInvocations(syncLogMapper, expenseMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(6001L);
        assertEquals("6001", service.collect(collectRequest(2001L), "k2"));
        verify(syncLogMapper, never()).insert(any(CanteenExpenseSyncLog.class));
        verify(syncLogMapper, never()).update(any(), any());
        verify(expenseMapper, never()).update(any(), any());
        verify(expenseMapper, never()).selectById(any());
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);

        when(syncLogMapper.insert(any(CanteenExpenseSyncLog.class))).thenThrow(new DuplicateKeyException("dup"));
        clearInvocations(businessHistoryService, auditTrail, idempotencyGuard);
        assertEquals("费用归集交接记录已存在，请刷新后重试", assertThrows(ServiceException.class,
                () -> service.collect(collectRequest(2001L), "k2")).getMessage());
        verify(expenseMapper, never()).update(any(), any());
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());

        when(syncLogMapper.insert(any(CanteenExpenseSyncLog.class))).thenAnswer(invocation -> {
            CanteenExpenseSyncLog entity = invocation.getArgument(0);
            entity.setId(6001L);
            return 1;
        });
        when(syncLogMapper.selectList(any())).thenReturn(List.of(
                syncLog(6002L, 1L, 2001L, "PENDING", null, 1)));
        when(syncLogMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(expenseMapper, businessHistoryService, auditTrail, idempotencyGuard);
        ServiceException logConflict = assertThrows(ServiceException.class,
                () -> service.collect(collectRequest(2001L), "k2"));
        assertTrue(logConflict.getMessage().contains("餐厅费用归集交接记录已被他人修改或删除，请刷新后重试"));
        verify(expenseMapper, never()).update(any(), any());
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());

        when(syncLogMapper.update(isNull(), any())).thenReturn(1);
        when(expenseMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(businessHistoryService, auditTrail, idempotencyGuard);
        ServiceException expenseConflict = assertThrows(ServiceException.class,
                () -> service.collect(collectRequest(2001L), "k2"));
        assertTrue(expenseConflict.getMessage().contains("餐厅日常费用已被他人修改或删除，请刷新后重试"));
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void markSuccess_writesBackSyncedAndIsIdempotentSameTarget() {
        when(syncLogMapper.selectById(6001L))
                .thenReturn(syncLog(6001L, 1L, 2001L, "PENDING", null, 1));

        service.markSuccess(1L, 6001L, successRequest(7001L, null), "k");

        ArgumentCaptor<LambdaUpdateWrapper> logWrapperCaptor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(syncLogMapper).update(isNull(), logWrapperCaptor.capture());
        LambdaUpdateWrapper logWrapper = logWrapperCaptor.getValue();
        String logSqlSet = logWrapper.getSqlSet();
        assertTrue(logSqlSet.contains("sync_status"));
        assertTrue(logSqlSet.contains("target_record_id"));
        assertTrue(logSqlSet.contains("result_message"));
        assertTrue(logSqlSet.contains("last_attempt_at"));
        assertTrue(hasParam(logWrapper, "SUCCESS"));
        assertTrue(hasParam(logWrapper, 7001L));

        ArgumentCaptor<LambdaUpdateWrapper> expenseWrapperCaptor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(expenseMapper).update(isNull(), expenseWrapperCaptor.capture());
        LambdaUpdateWrapper expenseWrapper = expenseWrapperCaptor.getValue();
        String expenseSqlSet = expenseWrapper.getSqlSet();
        assertTrue(expenseSqlSet.contains("gad10_collect_status"));
        assertTrue(expenseSqlSet.contains("gad10_expense_id"));
        assertTrue(expenseSqlSet.contains("gad10_synced_at"));
        assertTrue(expenseSqlSet.contains("updated_at"));
        assertTrue(hasParam(expenseWrapper, "SYNCED"));
        assertTrue(hasParam(expenseWrapper, 7001L));

        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(CanteenBaseConstants.HISTORY_EXPENSE), eq(2001L),
                eq(CanteenBaseConstants.HISTORY_CHANGE_STATUS), beforeCaptor.capture(), afterCaptor.capture(),
                eq("SUCCESS"), eq(2L));
        assertTrue(beforeCaptor.getValue().contains("\"gad10CollectStatus\":\"PENDING\""));
        String after = afterCaptor.getValue();
        assertTrue(after.contains("\"gad10CollectStatus\":\"SYNCED\""));
        assertTrue(after.contains("\"gad10ExpenseId\":\"7001\""));
        assertTrue(after.contains("\"gad10SyncedAt\":\"20"));
        verify(auditTrail).logStatus(eq(1L), eq(CanteenFinanceConstants.BIZ_EXPENSE), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("PENDING"), eq("SYNCED"),
                eq(CanteenFinanceConstants.ACTION_SYNC_SUCCESS), eq(operator), eq("SUCCESS"));
        verify(idempotencyGuard).record(eq(CanteenFinanceConstants.BIZ_EXPENSE_SYNC), eq("k"), anyString(),
                eq(6001L), eq(1L), eq(2L));

        clearInvocations(syncLogMapper, expenseMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(syncLogMapper.selectById(6001L))
                .thenReturn(syncLog(6001L, 1L, 2001L, "FAILED", null, 2));
        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CONFIRMED", "FAILED", null));
        service.markSuccess(1L, 6001L, successRequest(7002L, " 已生成费用单 "), "k");

        ArgumentCaptor<LambdaUpdateWrapper> customLogCaptor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(syncLogMapper).update(isNull(), customLogCaptor.capture());
        assertTrue(hasParam(customLogCaptor.getValue(), "已生成费用单"));
        assertTrue(hasParam(customLogCaptor.getValue(), 7002L));
        verify(businessHistoryService).record(eq(1L), eq(CanteenBaseConstants.HISTORY_EXPENSE), eq(2001L),
                eq(CanteenBaseConstants.HISTORY_CHANGE_STATUS), anyString(), anyString(),
                eq("已生成费用单"), eq(2L));
        verify(auditTrail).logStatus(eq(1L), eq(CanteenFinanceConstants.BIZ_EXPENSE), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("FAILED"), eq("SYNCED"),
                eq(CanteenFinanceConstants.ACTION_SYNC_SUCCESS), eq(operator), eq("已生成费用单"));
        verify(idempotencyGuard).record(eq(CanteenFinanceConstants.BIZ_EXPENSE_SYNC), eq("k"), anyString(),
                eq(6001L), eq(1L), eq(2L));

        clearInvocations(syncLogMapper, expenseMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(syncLogMapper.selectById(6001L))
                .thenReturn(syncLog(6001L, 1L, 2001L, "SUCCESS", 7001L, 1));
        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CONFIRMED", "SYNCED", 7001L));
        service.markSuccess(1L, 6001L, successRequest(7001L, null), "k2");
        verify(syncLogMapper, never()).update(any(), any());
        verify(expenseMapper, never()).update(any(), any());
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void markSuccess_guardsRequestLogStatusAndExpenseStatus() {
        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L, null, "k")).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.markSuccess(null, 6001L, successRequest(7001L, null), "k")).getMessage());
        assertEquals("归集交接记录ID不能为空", assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, null, successRequest(7001L, null), "k")).getMessage());
        assertEquals("目标费用记录ID不能为空", assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L, successRequest(null, null), "k")).getMessage());
        assertEquals("目标费用记录ID不能为空", assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L, successRequest(0L, null), "k")).getMessage());
        assertEquals("归集结果说明超长，最多 2000 字符", assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L,
                        successRequest(7001L, "x".repeat(2001)), "k")).getMessage());

        when(syncLogMapper.selectById(6001L)).thenReturn(null);
        assertEquals("餐厅费用归集交接记录不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L, successRequest(7001L, null), "k")).getMessage());
        when(syncLogMapper.selectById(6001L))
                .thenReturn(syncLog(6001L, 2L, 2001L, "PENDING", null, 1));
        assertEquals("餐厅费用归集交接记录不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L, successRequest(7001L, null), "k")).getMessage());

        when(syncLogMapper.selectById(6001L))
                .thenReturn(syncLog(6001L, 1L, 2001L, "REVERSED", 7001L, 1));
        assertEquals("归集记录已冲销，不允许标记成功", assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L, successRequest(7001L, null), "k")).getMessage());

        when(syncLogMapper.selectById(6001L))
                .thenReturn(syncLog(6001L, 1L, 2001L, "SUCCESS", 7001L, 1));
        assertEquals("归集记录已成功并绑定其他目标记录，禁止重复登记", assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L, successRequest(7002L, null), "k")).getMessage());

        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CONFIRMED", "PENDING", null));
        assertEquals("费用归集状态与成功回写不一致，请先核对", assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L, successRequest(7001L, null), "k")).getMessage());

        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CONFIRMED", "SYNCED", 7001L));
        service.markSuccess(1L, 6001L, successRequest(7001L, null), "k");

        when(syncLogMapper.selectById(6001L))
                .thenReturn(syncLog(6001L, 1L, 2001L, "OTHER", null, 1));
        assertEquals("当前归集状态不允许标记成功：OTHER", assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L, successRequest(7001L, null), "k")).getMessage());

        when(syncLogMapper.selectById(6001L))
                .thenReturn(syncLog(6001L, 1L, 2001L, "PENDING", null, 1));
        when(expenseMapper.selectById(2001L)).thenReturn(null);
        assertEquals("费用不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L, successRequest(7001L, null), "k")).getMessage());
        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 2L, "CONFIRMED", "PENDING", null));
        assertEquals("费用不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L, successRequest(7001L, null), "k")).getMessage());
        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "DRAFT", "PENDING", null));
        assertEquals("当前费用状态不允许回写归集结果：DRAFT", assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L, successRequest(7001L, null), "k")).getMessage());
        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CONFIRMED", "REVERSED", 7001L));
        assertEquals("费用归集已冲销，不允许标记成功", assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L, successRequest(7001L, null), "k")).getMessage());
        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CONFIRMED", "SYNCED", 7001L));
        assertEquals("费用已归集成功，不允许重复标记成功", assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L, successRequest(7001L, null), "k")).getMessage());
        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CONFIRMED", "OTHER", null));
        assertEquals("费用当前归集状态不允许标记成功：OTHER", assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L, successRequest(7001L, null), "k")).getMessage());

        verify(syncLogMapper, never()).update(any(), any());
        verify(expenseMapper, never()).update(any(), any());
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
    }

    @Test
    void markSuccess_guardsReplayAndCasConflicts() {
        when(syncLogMapper.selectById(6001L))
                .thenReturn(syncLog(6001L, 1L, 2001L, "PENDING", null, 1));
        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CONFIRMED", "PENDING", null));

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(6001L);
        service.markSuccess(1L, 6001L, successRequest(7001L, null), "k2");
        verify(syncLogMapper, never()).update(any(), any());
        verify(expenseMapper, never()).update(any(), any());
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);

        when(syncLogMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(expenseMapper, businessHistoryService, auditTrail, idempotencyGuard);
        ServiceException logConflict = assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L, successRequest(7001L, null), "k2"));
        assertTrue(logConflict.getMessage().contains("餐厅费用归集交接记录已被他人修改或删除，请刷新后重试"));
        verify(expenseMapper, never()).update(any(), any());
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());

        when(syncLogMapper.update(isNull(), any())).thenReturn(1);
        when(expenseMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(businessHistoryService, auditTrail, idempotencyGuard);
        ServiceException expenseConflict = assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L, successRequest(7001L, null), "k2"));
        assertTrue(expenseConflict.getMessage().contains("餐厅日常费用已被他人修改或删除，请刷新后重试"));
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void markFailed_writesBackFailedAndGuards() {
        when(syncLogMapper.selectById(6001L))
                .thenReturn(syncLog(6001L, 1L, 2001L, "PENDING", null, 1));

        service.markFailed(1L, 6001L, failRequest(" GAD-10 超时 "), "k");

        ArgumentCaptor<LambdaUpdateWrapper> logWrapperCaptor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(syncLogMapper).update(isNull(), logWrapperCaptor.capture());
        LambdaUpdateWrapper logWrapper = logWrapperCaptor.getValue();
        assertTrue(logWrapper.getSqlSet().contains("sync_status"));
        assertTrue(logWrapper.getSqlSet().contains("result_message"));
        assertTrue(logWrapper.getSqlSet().contains("last_attempt_at"));
        assertTrue(hasParam(logWrapper, "FAILED"));
        assertTrue(hasParam(logWrapper, "GAD-10 超时"));

        ArgumentCaptor<LambdaUpdateWrapper> expenseWrapperCaptor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(expenseMapper).update(isNull(), expenseWrapperCaptor.capture());
        assertTrue(expenseWrapperCaptor.getValue().getSqlSet().contains("gad10_collect_status"));
        assertTrue(hasParam(expenseWrapperCaptor.getValue(), "FAILED"));

        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(CanteenBaseConstants.HISTORY_EXPENSE), eq(2001L),
                eq(CanteenBaseConstants.HISTORY_CHANGE_STATUS), anyString(), afterCaptor.capture(),
                eq("GAD-10 超时"), eq(2L));
        assertTrue(afterCaptor.getValue().contains("\"gad10CollectStatus\":\"FAILED\""));
        verify(auditTrail).logStatus(eq(1L), eq(CanteenFinanceConstants.BIZ_EXPENSE), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("PENDING"), eq("FAILED"),
                eq(CanteenFinanceConstants.ACTION_SYNC_FAIL), eq(operator), eq("GAD-10 超时"));
        verify(idempotencyGuard).record(eq(CanteenFinanceConstants.BIZ_EXPENSE_SYNC), eq("k"), anyString(),
                eq(6001L), eq(1L), eq(2L));

        clearInvocations(syncLogMapper, expenseMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(syncLogMapper.selectById(6001L))
                .thenReturn(syncLog(6001L, 1L, 2001L, "FAILED", null, 2));
        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CONFIRMED", "FAILED", null));
        service.markFailed(1L, 6001L, failRequest("再次失败"), "k");
        verify(auditTrail).logStatus(eq(1L), eq(CanteenFinanceConstants.BIZ_EXPENSE), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("FAILED"), eq("FAILED"),
                eq(CanteenFinanceConstants.ACTION_SYNC_FAIL), eq(operator), eq("再次失败"));

        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> service.markFailed(1L, 6001L, null, "k")).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.markFailed(null, 6001L, failRequest("x"), "k")).getMessage());
        assertEquals("归集交接记录ID不能为空", assertThrows(ServiceException.class,
                () -> service.markFailed(1L, null, failRequest("x"), "k")).getMessage());
        assertEquals("失败原因不能为空", assertThrows(ServiceException.class,
                () -> service.markFailed(1L, 6001L, failRequest(null), "k")).getMessage());
        assertEquals("失败原因不能为空", assertThrows(ServiceException.class,
                () -> service.markFailed(1L, 6001L, failRequest("  "), "k")).getMessage());
        assertEquals("失败原因超长，最多 2000 字符", assertThrows(ServiceException.class,
                () -> service.markFailed(1L, 6001L, failRequest("x".repeat(2001)), "k")).getMessage());

        when(syncLogMapper.selectById(6001L)).thenReturn(null);
        assertEquals("餐厅费用归集交接记录不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.markFailed(1L, 6001L, failRequest("x"), "k")).getMessage());
        when(syncLogMapper.selectById(6001L))
                .thenReturn(syncLog(6001L, 2L, 2001L, "PENDING", null, 1));
        assertEquals("餐厅费用归集交接记录不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.markFailed(1L, 6001L, failRequest("x"), "k")).getMessage());

        when(syncLogMapper.selectById(6001L))
                .thenReturn(syncLog(6001L, 1L, 2001L, "SUCCESS", 7001L, 1));
        assertEquals("归集记录已成功，不可标记失败", assertThrows(ServiceException.class,
                () -> service.markFailed(1L, 6001L, failRequest("x"), "k")).getMessage());
        when(syncLogMapper.selectById(6001L))
                .thenReturn(syncLog(6001L, 1L, 2001L, "REVERSED", 7001L, 1));
        assertEquals("归集记录已冲销，不可标记失败", assertThrows(ServiceException.class,
                () -> service.markFailed(1L, 6001L, failRequest("x"), "k")).getMessage());
        when(syncLogMapper.selectById(6001L))
                .thenReturn(syncLog(6001L, 1L, 2001L, "OTHER", null, 1));
        assertEquals("当前归集状态不允许标记失败：OTHER", assertThrows(ServiceException.class,
                () -> service.markFailed(1L, 6001L, failRequest("x"), "k")).getMessage());

        when(syncLogMapper.selectById(6001L))
                .thenReturn(syncLog(6001L, 1L, 2001L, "PENDING", null, 1));
        when(expenseMapper.selectById(2001L)).thenReturn(null);
        assertEquals("费用不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.markFailed(1L, 6001L, failRequest("x"), "k")).getMessage());
        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "DRAFT", "PENDING", null));
        assertEquals("当前费用状态不允许回写归集结果：DRAFT", assertThrows(ServiceException.class,
                () -> service.markFailed(1L, 6001L, failRequest("x"), "k")).getMessage());
        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CONFIRMED", "REVERSED", 7001L));
        assertEquals("费用归集已冲销，不可标记失败", assertThrows(ServiceException.class,
                () -> service.markFailed(1L, 6001L, failRequest("x"), "k")).getMessage());
        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CONFIRMED", "SYNCED", 7001L));
        assertEquals("费用已归集成功，不可标记失败", assertThrows(ServiceException.class,
                () -> service.markFailed(1L, 6001L, failRequest("x"), "k")).getMessage());
        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CONFIRMED", "OTHER", null));
        assertEquals("费用当前归集状态不允许标记失败：OTHER", assertThrows(ServiceException.class,
                () -> service.markFailed(1L, 6001L, failRequest("x"), "k")).getMessage());
    }

    @Test
    void markFailed_guardsReplayAndCasConflicts() {
        when(syncLogMapper.selectById(6001L))
                .thenReturn(syncLog(6001L, 1L, 2001L, "PENDING", null, 1));
        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CONFIRMED", "PENDING", null));

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(6001L);
        service.markFailed(1L, 6001L, failRequest("x"), "k2");
        verify(syncLogMapper, never()).update(any(), any());
        verify(expenseMapper, never()).update(any(), any());
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);

        when(syncLogMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(expenseMapper, businessHistoryService, auditTrail, idempotencyGuard);
        ServiceException logConflict = assertThrows(ServiceException.class,
                () -> service.markFailed(1L, 6001L, failRequest("x"), "k2"));
        assertTrue(logConflict.getMessage().contains("餐厅费用归集交接记录已被他人修改或删除，请刷新后重试"));
        verify(expenseMapper, never()).update(any(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());

        when(syncLogMapper.update(isNull(), any())).thenReturn(1);
        when(expenseMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(businessHistoryService, auditTrail, idempotencyGuard);
        ServiceException expenseConflict = assertThrows(ServiceException.class,
                () -> service.markFailed(1L, 6001L, failRequest("x"), "k2"));
        assertTrue(expenseConflict.getMessage().contains("餐厅日常费用已被他人修改或删除，请刷新后重试"));
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void reverse_updatesStatusKeepsExpenseLinkAndGuards() {
        CanteenExpense synced = expense(2001L, 1L, "CONFIRMED", "SYNCED", 7001L);
        when(expenseMapper.selectById(2001L)).thenReturn(synced);
        when(syncLogMapper.selectById(6001L))
                .thenReturn(syncLog(6001L, 1L, 2001L, "SUCCESS", 7001L, 1));

        service.reverse(1L, 6001L, reverseRequest(" 重复记账 "), "k");

        ArgumentCaptor<LambdaUpdateWrapper> logWrapperCaptor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(syncLogMapper).update(isNull(), logWrapperCaptor.capture());
        LambdaUpdateWrapper logWrapper = logWrapperCaptor.getValue();
        assertTrue(logWrapper.getSqlSet().contains("sync_status"));
        assertTrue(logWrapper.getSqlSet().contains("result_message"));
        assertTrue(hasParam(logWrapper, "REVERSED"));
        assertTrue(hasParam(logWrapper, "冲销：重复记账"));

        ArgumentCaptor<LambdaUpdateWrapper> expenseWrapperCaptor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(expenseMapper).update(isNull(), expenseWrapperCaptor.capture());
        LambdaUpdateWrapper expenseWrapper = expenseWrapperCaptor.getValue();
        String expenseSqlSet = expenseWrapper.getSqlSet();
        expenseWrapper.getTargetSql();
        assertTrue(expenseSqlSet.contains("gad10_collect_status"));
        assertFalse(expenseSqlSet.contains("gad10_expense_id"));
        assertFalse(expenseSqlSet.contains("gad10_synced_at"));
        assertTrue(hasParam(expenseWrapper, "REVERSED"));
        assertFalse(hasParam(expenseWrapper, 7001L));

        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(CanteenBaseConstants.HISTORY_EXPENSE), eq(2001L),
                eq(CanteenBaseConstants.HISTORY_CHANGE_STATUS), beforeCaptor.capture(), afterCaptor.capture(),
                eq("重复记账"), eq(2L));
        assertTrue(beforeCaptor.getValue().contains("\"gad10CollectStatus\":\"SYNCED\""));
        String after = afterCaptor.getValue();
        assertTrue(after.contains("\"gad10CollectStatus\":\"REVERSED\""));
        assertTrue(after.contains("\"gad10ExpenseId\":\"7001\""));
        assertTrue(after.contains("\"gad10SyncedAt\":\"2026-06-16 11:00:00\""));
        verify(auditTrail).logStatus(eq(1L), eq(CanteenFinanceConstants.BIZ_EXPENSE), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("SYNCED"), eq("REVERSED"),
                eq(CanteenFinanceConstants.ACTION_SYNC_REVERSE), eq(operator), eq("重复记账"));
        verify(idempotencyGuard).record(eq(CanteenFinanceConstants.BIZ_EXPENSE_SYNC), eq("k"), anyString(),
                eq(6001L), eq(1L), eq(2L));

        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> service.reverse(1L, 6001L, null, "k")).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.reverse(null, 6001L, reverseRequest("x"), "k")).getMessage());
        assertEquals("归集交接记录ID不能为空", assertThrows(ServiceException.class,
                () -> service.reverse(1L, null, reverseRequest("x"), "k")).getMessage());
        assertEquals("冲销原因不能为空", assertThrows(ServiceException.class,
                () -> service.reverse(1L, 6001L, reverseRequest(null), "k")).getMessage());
        assertEquals("冲销原因不能为空", assertThrows(ServiceException.class,
                () -> service.reverse(1L, 6001L, reverseRequest(" "), "k")).getMessage());
        assertEquals("冲销原因超长，最多 1000 字符", assertThrows(ServiceException.class,
                () -> service.reverse(1L, 6001L, reverseRequest("x".repeat(1001)), "k")).getMessage());

        clearInvocations(syncLogMapper, expenseMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(syncLogMapper.selectById(6001L)).thenReturn(null);
        assertEquals("餐厅费用归集交接记录不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.reverse(1L, 6001L, reverseRequest("x"), "k")).getMessage());
        when(syncLogMapper.selectById(6001L))
                .thenReturn(syncLog(6001L, 2L, 2001L, "SUCCESS", 7001L, 1));
        assertEquals("餐厅费用归集交接记录不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.reverse(1L, 6001L, reverseRequest("x"), "k")).getMessage());

        when(syncLogMapper.selectById(6001L))
                .thenReturn(syncLog(6001L, 1L, 2001L, "REVERSED", 7001L, 1));
        assertEquals("归集记录已冲销，不允许重复冲销", assertThrows(ServiceException.class,
                () -> service.reverse(1L, 6001L, reverseRequest("x"), "k")).getMessage());
        when(syncLogMapper.selectById(6001L))
                .thenReturn(syncLog(6001L, 1L, 2001L, "PENDING", null, 1));
        assertEquals("仅已归集成功（SUCCESS）的交接记录允许冲销，当前状态：PENDING",
                assertThrows(ServiceException.class,
                        () -> service.reverse(1L, 6001L, reverseRequest("x"), "k")).getMessage());

        when(syncLogMapper.selectById(6001L))
                .thenReturn(syncLog(6001L, 1L, 2001L, "SUCCESS", 7001L, 1));
        when(expenseMapper.selectById(2001L)).thenReturn(null);
        assertEquals("费用不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.reverse(1L, 6001L, reverseRequest("x"), "k")).getMessage());
        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 2L, "CONFIRMED", "SYNCED", 7001L));
        assertEquals("费用不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.reverse(1L, 6001L, reverseRequest("x"), "k")).getMessage());
        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "DRAFT", "SYNCED", 7001L));
        assertEquals("当前费用状态不允许冲销费用归集：DRAFT", assertThrows(ServiceException.class,
                () -> service.reverse(1L, 6001L, reverseRequest("x"), "k")).getMessage());
        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CONFIRMED", "REVERSED", 7001L));
        assertEquals("费用归集已冲销，不可冲销", assertThrows(ServiceException.class,
                () -> service.reverse(1L, 6001L, reverseRequest("x"), "k")).getMessage());
        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CONFIRMED", "PENDING", null));
        assertEquals("费用当前归集状态不允许冲销：PENDING", assertThrows(ServiceException.class,
                () -> service.reverse(1L, 6001L, reverseRequest("x"), "k")).getMessage());
        verify(syncLogMapper, never()).update(any(), any());
        verify(expenseMapper, never()).update(any(), any());
    }

    @Test
    void reverse_guardsReplayAndCasConflicts() {
        CanteenExpense synced = expense(2001L, 1L, "CONFIRMED", "SYNCED", 7001L);
        when(expenseMapper.selectById(2001L)).thenReturn(synced);
        when(syncLogMapper.selectById(6001L))
                .thenReturn(syncLog(6001L, 1L, 2001L, "SUCCESS", 7001L, 1));

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(6001L);
        service.reverse(1L, 6001L, reverseRequest("x"), "k2");
        verify(syncLogMapper, never()).update(any(), any());
        verify(expenseMapper, never()).update(any(), any());
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);

        when(syncLogMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(expenseMapper, businessHistoryService, auditTrail, idempotencyGuard);
        ServiceException logConflict = assertThrows(ServiceException.class,
                () -> service.reverse(1L, 6001L, reverseRequest("x"), "k2"));
        assertTrue(logConflict.getMessage().contains("餐厅费用归集交接记录已被他人修改或删除，请刷新后重试"));
        verify(expenseMapper, never()).update(any(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());

        when(syncLogMapper.update(isNull(), any())).thenReturn(1);
        when(expenseMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(businessHistoryService, auditTrail, idempotencyGuard);
        ServiceException expenseConflict = assertThrows(ServiceException.class,
                () -> service.reverse(1L, 6001L, reverseRequest("x"), "k2"));
        assertTrue(expenseConflict.getMessage().contains("餐厅日常费用已被他人修改或删除，请刷新后重试"));
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void check_consistentAndReadOnly() {
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.check(null, 2001L)).getMessage());
        assertEquals("费用ID不能为空", assertThrows(ServiceException.class,
                () -> service.check(1L, null)).getMessage());
        assertEquals("费用ID不能为空", assertThrows(ServiceException.class,
                () -> service.check(1L, 0L)).getMessage());

        when(expenseMapper.selectById(2001L)).thenReturn(null);
        assertEquals("费用不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.check(1L, 2001L)).getMessage());
        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 2L, "CONFIRMED", "PENDING", null));
        assertEquals("费用不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.check(1L, 2001L)).getMessage());

        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CONFIRMED", "SYNCED", 7001L));
        when(syncLogMapper.selectList(any())).thenReturn(List.of(
                syncLog(6001L, 1L, 2001L, "SUCCESS", 7001L, 1)));
        CanteenExpenseSyncCheckVO consistent = service.check(1L, 2001L);
        assertTrue(consistent.getConsistent());
        assertTrue(consistent.getDifferences().isEmpty());
        assertEquals("2001", consistent.getExpenseId());
        assertEquals("GAD-CEX000001", consistent.getExpenseNo());
        assertEquals("CONFIRMED", consistent.getExpenseStatus());
        assertEquals("SYNCED", consistent.getExpenseCollectStatus());
        assertEquals("7001", consistent.getGad10ExpenseId());
        assertEquals("6001", consistent.getSyncLogId());
        assertEquals("GAD-CANTEEN-EXPENSE-2001", consistent.getSyncKey());
        assertEquals("SUCCESS", consistent.getSyncStatus());
        assertEquals("7001", consistent.getTargetRecordId());
        assertEquals(1, consistent.getAttemptCount());
        assertNotNull(consistent.getCheckedAt());
        verify(syncLogMapper, never()).insert(any(CanteenExpenseSyncLog.class));
        verify(syncLogMapper, never()).update(any(), any());
        verify(syncLogMapper, never()).delete(any());
        verify(expenseMapper, never()).update(any(), any());
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());

        ArgumentCaptor<LambdaQueryWrapper> queryCaptor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(syncLogMapper).selectList(queryCaptor.capture());
        String querySql = queryCaptor.getValue().getTargetSql();
        assertTrue(querySql.contains("company_id ="));
        assertTrue(querySql.contains("sync_key ="));
        assertTrue(queryCaptor.getValue().getParamNameValuePairs().containsValue(1L));
        assertTrue(queryCaptor.getValue().getParamNameValuePairs().containsValue("GAD-CANTEEN-EXPENSE-2001"));

        when(syncLogMapper.selectList(any())).thenReturn(List.of());
        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CONFIRMED", "PENDING", null));
        CanteenExpenseSyncCheckVO missingLogPending = service.check(1L, 2001L);
        assertTrue(missingLogPending.getConsistent());
        assertTrue(missingLogPending.getDifferences().isEmpty());
        assertNull(missingLogPending.getSyncLogId());
        assertEquals("GAD-CANTEEN-EXPENSE-2001", missingLogPending.getSyncKey());
    }

    @Test
    void check_reportsDifferences() {
        when(syncLogMapper.selectList(any())).thenReturn(List.of());

        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CONFIRMED", "SYNCED", 7001L));
        CanteenExpenseSyncCheckVO missingLog = service.check(1L, 2001L);
        assertFalse(missingLog.getConsistent());
        assertEquals(List.of(
                "费用归集状态为 SYNCED，但缺少对应的归集交接记录",
                "费用已绑定 GAD-10 记录ID 7001，但缺少对应的归集交接记录"), missingLog.getDifferences());

        when(syncLogMapper.selectList(any())).thenReturn(List.of(
                syncLog(6001L, 1L, 2001L, "SUCCESS", 7001L, 1)));
        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CONFIRMED", "PENDING", null));
        CanteenExpenseSyncCheckVO statusMismatch = service.check(1L, 2001L);
        assertFalse(statusMismatch.getConsistent());
        assertEquals(List.of(
                "费用归集状态(PENDING)与交接记录状态(SUCCESS)不一致，期望费用归集状态为 SYNCED",
                "交接记录目标记录ID(7001)与费用 GAD-10 记录ID(null)不一致"), statusMismatch.getDifferences());

        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CONFIRMED", "SYNCED", 7001L));
        when(syncLogMapper.selectList(any())).thenReturn(List.of(
                syncLog(6001L, 1L, 2001L, "SUCCESS", 7002L, 1)));
        CanteenExpenseSyncCheckVO targetMismatch = service.check(1L, 2001L);
        assertEquals(List.of("交接记录目标记录ID(7002)与费用 GAD-10 记录ID(7001)不一致"),
                targetMismatch.getDifferences());

        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CONFIRMED", "SYNCED", null));
        when(syncLogMapper.selectList(any())).thenReturn(List.of(
                syncLog(6001L, 1L, 2001L, "SUCCESS", null, 1)));
        CanteenExpenseSyncCheckVO successWithoutTarget = service.check(1L, 2001L);
        assertEquals(List.of("归集交接记录已成功但缺少目标记录ID"),
                successWithoutTarget.getDifferences());

        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CONFIRMED", "SYNCED", 7001L));
        when(syncLogMapper.selectList(any())).thenReturn(List.of(
                syncLog(6001L, 1L, 2001L, "REVERSED", 7001L, 1)));
        CanteenExpenseSyncCheckVO reversedButSynced = service.check(1L, 2001L);
        assertEquals(2, reversedButSynced.getDifferences().size());
        assertTrue(reversedButSynced.getDifferences().contains(
                "费用归集状态(SYNCED)与交接记录状态(REVERSED)不一致，期望费用归集状态为 REVERSED"));
        assertTrue(reversedButSynced.getDifferences().contains(
                "交接记录已冲销(REVERSED)，但费用归集状态仍为 SYNCED"));

        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CONFIRMED", "PENDING", null));
        when(syncLogMapper.selectList(any())).thenReturn(List.of(
                syncLog(6001L, 1L, 2001L, "OTHER", null, 1)));
        CanteenExpenseSyncCheckVO unknownStatus = service.check(1L, 2001L);
        assertEquals(List.of("归集交接记录状态异常：OTHER"), unknownStatus.getDifferences());

        when(expenseMapper.selectById(2001L))
                .thenReturn(expense(2001L, 1L, "CONFIRMED", "SYNCED", 7001L));
        when(syncLogMapper.selectList(any())).thenReturn(List.of(
                syncLog(6001L, 1L, 9999L, "SUCCESS", 7001L, 1)));
        CanteenExpenseSyncCheckVO wrongSourceId = service.check(1L, 2001L);
        assertEquals(List.of("交接记录关联费用ID(9999)与当前费用ID(2001)不一致"),
                wrongSourceId.getDifferences());

        CanteenExpenseSyncLog wrongType = syncLog(6001L, 1L, 2001L, "SUCCESS", 7001L, 1);
        wrongType.setSourceType(CanteenFinanceConstants.SOURCE_MEAL_SUBSIDY);
        when(syncLogMapper.selectList(any())).thenReturn(List.of(wrongType));
        CanteenExpenseSyncCheckVO wrongSourceType = service.check(1L, 2001L);
        assertEquals(List.of("交接记录来源类型(MEAL_SUBSIDY)与餐厅日常费用(CANTEEN_EXPENSE)不一致"),
                wrongSourceType.getDifferences());

        when(syncLogMapper.selectList(any())).thenReturn(List.of(
                syncLog(6001L, 2L, 2001L, "SUCCESS", 7001L, 1)));
        CanteenExpenseSyncCheckVO wrongCompany = service.check(1L, 2001L);
        assertEquals(List.of("交接记录所属公司(2)与当前公司(1)不一致"),
                wrongCompany.getDifferences());
    }

    @Test
    void pageAndDetail_enforceCompanyAndFormatVO() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> service.page(null)).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.page(new CanteenExpenseSyncLogQuery())).getMessage());

        CanteenExpenseSyncLogQuery badSourceType = new CanteenExpenseSyncLogQuery();
        badSourceType.setCompanyId(1L);
        badSourceType.setSourceType("X");
        assertEquals("来源类型不正确：X", assertThrows(ServiceException.class,
                () -> service.page(badSourceType)).getMessage());

        CanteenExpenseSyncLogQuery badSourceId = new CanteenExpenseSyncLogQuery();
        badSourceId.setCompanyId(1L);
        badSourceId.setSourceId(0L);
        assertEquals("来源费用ID格式不正确", assertThrows(ServiceException.class,
                () -> service.page(badSourceId)).getMessage());

        CanteenExpenseSyncLogQuery badStatus = new CanteenExpenseSyncLogQuery();
        badStatus.setCompanyId(1L);
        badStatus.setSyncStatus("X");
        assertEquals("交接状态不正确：X", assertThrows(ServiceException.class,
                () -> service.page(badStatus)).getMessage());

        CanteenExpenseSyncLogQuery query = new CanteenExpenseSyncLogQuery();
        query.setCompanyId(1L);
        query.setSourceType("canteen_expense");
        query.setSourceId(2001L);
        query.setSyncStatus("pending");
        query.setKeyword(" GAD ");
        CanteenExpenseSyncLog row = syncLog(6001L, 1L, 2001L, "PENDING", null, 1);
        row.setResultMessage("等待处理");
        Page<CanteenExpenseSyncLog> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(row));
        when(syncLogMapper.selectPage(any(), any())).thenReturn(page);

        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        CanteenExpenseSyncLogVO vo = result.getRecords().get(0);
        assertEquals("6001", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("CANTEEN_EXPENSE", vo.getSourceType());
        assertEquals("2001", vo.getSourceId());
        assertEquals("GAD-CANTEEN-EXPENSE-2001", vo.getSyncKey());
        assertEquals("GAD-10", vo.getTargetModule());
        assertNull(vo.getTargetRecordId());
        assertEquals("{\"expenseId\":\"2001\"}", vo.getPayloadSnapshot());
        assertEquals("PENDING", vo.getSyncStatus());
        assertEquals(1, vo.getAttemptCount());
        assertEquals("2026-01-01 09:00:00", vo.getLastAttemptAt());
        assertEquals("等待处理", vo.getResultMessage());
        assertEquals("2026-01-01 09:00:00", vo.getCreatedAt());
        assertEquals("2026-01-02 09:00:00", vo.getUpdatedAt());
        verify(syncLogMapper).selectPage(any(), any());

        when(syncLogMapper.selectPage(any(), any())).thenReturn(null);
        var empty = service.page(query);
        assertTrue(empty.getRecords().isEmpty());
        assertEquals(0L, empty.getTotal());

        clearInvocations(syncLogMapper);
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.detail(null, 6001L)).getMessage());
        assertEquals("归集交接记录ID不能为空", assertThrows(ServiceException.class,
                () -> service.detail(1L, null)).getMessage());
        when(syncLogMapper.selectById(6001L)).thenReturn(null);
        assertEquals("餐厅费用归集交接记录不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 6001L)).getMessage());
        when(syncLogMapper.selectById(6001L))
                .thenReturn(syncLog(6001L, 2L, 2001L, "PENDING", null, 1));
        assertEquals("餐厅费用归集交接记录不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 6001L)).getMessage());
        when(syncLogMapper.selectById(6001L))
                .thenReturn(syncLog(6001L, 1L, 2001L, "SUCCESS", 7001L, 2));
        CanteenExpenseSyncLogVO detail = service.detail(1L, 6001L);
        assertEquals("6001", detail.getId());
        assertEquals("SUCCESS", detail.getSyncStatus());
        assertEquals("7001", detail.getTargetRecordId());
        assertEquals(2, detail.getAttemptCount());
    }
}
