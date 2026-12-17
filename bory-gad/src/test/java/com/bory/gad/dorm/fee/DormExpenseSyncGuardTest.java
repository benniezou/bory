package com.bory.gad.dorm.fee;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.service.IDormBusinessHistoryService;
import com.bory.gad.dorm.fee.constants.DormFeeConstants;
import com.bory.gad.dorm.fee.domain.DormBill;
import com.bory.gad.dorm.fee.domain.DormBillLine;
import com.bory.gad.dorm.fee.domain.DormExpenseSyncLog;
import com.bory.gad.dorm.fee.dto.DormExpenseSyncFailRequest;
import com.bory.gad.dorm.fee.dto.DormExpenseSyncLogQuery;
import com.bory.gad.dorm.fee.dto.DormExpenseSyncReverseRequest;
import com.bory.gad.dorm.fee.dto.DormExpenseSyncSuccessRequest;
import com.bory.gad.dorm.fee.dto.DormExpenseSyncTriggerRequest;
import com.bory.gad.dorm.fee.mapper.DormBillLineMapper;
import com.bory.gad.dorm.fee.mapper.DormBillMapper;
import com.bory.gad.dorm.fee.mapper.DormExpenseSyncLogMapper;
import com.bory.gad.dorm.fee.service.impl.DormExpenseSyncServiceImpl;
import com.bory.gad.dorm.fee.service.impl.DormExpenseSyncTxService;
import com.bory.gad.dorm.fee.vo.DormExpenseSyncCheckVO;
import com.bory.gad.dorm.fee.vo.DormExpenseSyncLogVO;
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
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * GAD-06 6D GAD-10 费用归集交接守卫：sync_key 固定 GAD-DORM-BILL-{billId}、首次 trigger 新建 PENDING
 * 记录（attempt=1）并写载荷快照、已有可重试记录复用并 attempt+1 刷新载荷、仅 CONFIRMED/ISSUED/
 * PARTIAL_PAID/PAID 账单且归集 PENDING/FAILED 可发起、mark-success 回写目标记录与 SUCCESS 默认说明
 * 并联动账单 SYNCED+gad10_expense_id+gad10_synced_at（同目标幂等）、mark-failed 必填失败原因并联动
 * 账单 FAILED、reverse 仅 SUCCESS/SYNCED → REVERSED（结果说明记“冲销：原因”，保留账单 expense_id/
 * synced_at 追踪）、check 只读对账并返回差异清单、业务历史（businessType=BILL）+审计（GAD_DORM_BILL）
 * +幂等重放+CAS 冲突。GAD-10 未实现，本批不调用外部服务、不生成凭证/付款。
 */
@SuppressWarnings({"rawtypes", "unchecked"})
class DormExpenseSyncGuardTest extends DormFeeGuardTestBase {

    private DormExpenseSyncLogMapper syncLogMapper;

    private DormBillMapper billMapper;

    private DormBillLineMapper lineMapper;

    private IDormBusinessHistoryService businessHistoryService;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private DormExpenseSyncServiceImpl service;

    @BeforeEach
    void setUp() {
        syncLogMapper = mock(DormExpenseSyncLogMapper.class);
        billMapper = mock(DormBillMapper.class);
        lineMapper = mock(DormBillLineMapper.class);
        businessHistoryService = mock(IDormBusinessHistoryService.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        DormExpenseSyncTxService realTx = new DormExpenseSyncTxService(syncLogMapper, billMapper,
                businessHistoryService, auditTrail, idempotencyGuard);
        service = new DormExpenseSyncServiceImpl(realTx, syncLogMapper, billMapper, lineMapper,
                idempotencyGuard, companyScopeResolver);

        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.requireKey("k2")).thenReturn("k2");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(syncLogMapper.insert(any(DormExpenseSyncLog.class))).thenAnswer(invocation -> {
            DormExpenseSyncLog entity = invocation.getArgument(0);
            entity.setId(6001L);
            return 1;
        });
        when(syncLogMapper.update(isNull(), any())).thenReturn(1);
        when(syncLogMapper.selectList(any())).thenReturn(List.of());
        when(billMapper.update(isNull(), any())).thenReturn(1);
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "CONFIRMED", "PENDING", null));
        when(lineMapper.selectList(any())).thenReturn(List.of(line(3001L, 2001L, 1, "1200.00")));
    }

    private static DormBill bill(long id, long companyId, String billStatus, String collectStatus, Long expenseId) {
        DormBill bill = new DormBill();
        bill.setId(id);
        bill.setCompanyId(companyId);
        bill.setBillNo("GAD-DB000001");
        bill.setEmployeeId(9001L);
        bill.setEmployeeName("张三");
        bill.setAllocationId(5001L);
        bill.setBuildingId(10L);
        bill.setRoomId(20L);
        bill.setBedId(30L);
        bill.setBillingPeriod("2026-06");
        bill.setBillingStartDate(LocalDate.of(2026, 6, 1));
        bill.setBillingEndDate(LocalDate.of(2026, 6, 30));
        bill.setTotalAmount(new BigDecimal("1200.00"));
        bill.setPaidAmount(new BigDecimal("0.00"));
        bill.setOutstandingAmount(new BigDecimal("1200.00"));
        bill.setCurrencyCode("CNY");
        bill.setBillStatus(billStatus);
        bill.setGad10CollectStatus(collectStatus);
        bill.setGad10ExpenseId(expenseId);
        bill.setRemark("备注");
        bill.setCreatedBy(7L);
        bill.setCreatedAt(LocalDateTime.of(2026, 1, 1, 9, 0));
        bill.setUpdatedAt(LocalDateTime.of(2026, 1, 2, 9, 0));
        return bill;
    }

    private static DormExpenseSyncLog syncLog(long id, long companyId, long billId, String syncStatus,
                                              Long targetRecordId, int attemptCount) {
        DormExpenseSyncLog log = new DormExpenseSyncLog();
        log.setId(id);
        log.setCompanyId(companyId);
        log.setBillId(billId);
        log.setSyncKey(DormFeeConstants.SYNC_KEY_PREFIX + billId);
        log.setTargetModule(DormFeeConstants.SYNC_TARGET_MODULE);
        log.setTargetRecordId(targetRecordId);
        log.setPayloadSnapshot("{\"billId\":\"" + billId + "\"}");
        log.setSyncStatus(syncStatus);
        log.setAttemptCount(attemptCount);
        log.setLastAttemptAt(LocalDateTime.of(2026, 1, 1, 9, 0));
        log.setResultMessage(null);
        log.setCreatedAt(LocalDateTime.of(2026, 1, 1, 9, 0));
        log.setUpdatedAt(LocalDateTime.of(2026, 1, 2, 9, 0));
        return log;
    }

    private static DormBillLine line(long id, long billId, int lineNo, String amount) {
        DormBillLine line = new DormBillLine();
        line.setId(id);
        line.setBillId(billId);
        line.setLineNo(lineNo);
        line.setFeeType("RENT");
        line.setFeeRuleId(4001L);
        line.setFeeDescription("6月租金");
        line.setQuantity(BigDecimal.ONE);
        line.setUnitCode("月");
        line.setUnitPrice(new BigDecimal(amount));
        line.setAmount(new BigDecimal(amount));
        line.setCurrencyCode("CNY");
        line.setUsageStartDate(LocalDate.of(2026, 6, 1));
        line.setUsageEndDate(LocalDate.of(2026, 6, 30));
        line.setCalculationSnapshot("{\"source\":\"FEE_RULE\"}");
        return line;
    }

    private static DormExpenseSyncTriggerRequest triggerRequest(Long billId) {
        DormExpenseSyncTriggerRequest request = new DormExpenseSyncTriggerRequest();
        request.setCompanyId(1L);
        request.setBillId(billId);
        return request;
    }

    private static DormExpenseSyncSuccessRequest successRequest(Long targetRecordId, String message) {
        DormExpenseSyncSuccessRequest request = new DormExpenseSyncSuccessRequest();
        request.setTargetRecordId(targetRecordId);
        request.setResultMessage(message);
        return request;
    }

    private static DormExpenseSyncFailRequest failRequest(String message) {
        DormExpenseSyncFailRequest request = new DormExpenseSyncFailRequest();
        request.setResultMessage(message);
        return request;
    }

    private static DormExpenseSyncReverseRequest reverseRequest(String reason) {
        DormExpenseSyncReverseRequest request = new DormExpenseSyncReverseRequest();
        request.setReason(reason);
        return request;
    }

    private static boolean hasParam(LambdaUpdateWrapper wrapper, Object value) {
        return wrapper.getParamNameValuePairs().containsValue(value);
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
    void trigger_createsPendingLogWithPayloadAndWritesHistoryAudit() {
        String id = service.trigger(triggerRequest(2001L), "k");
        assertEquals("6001", id);
        verify(companyScopeResolver, org.mockito.Mockito.atLeastOnce()).assertWritable(2L, 1L);

        ArgumentCaptor<DormExpenseSyncLog> logCaptor = ArgumentCaptor.forClass(DormExpenseSyncLog.class);
        verify(syncLogMapper).insert(logCaptor.capture());
        DormExpenseSyncLog saved = logCaptor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(2001L, saved.getBillId());
        assertEquals("GAD-DORM-BILL-2001", saved.getSyncKey());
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
        assertTrue(payload.contains("\"billId\":\"2001\""));
        assertTrue(payload.contains("\"billNo\":\"GAD-DB000001\""));
        assertTrue(payload.contains("\"totalAmount\":\"1200.00\""));
        assertTrue(payload.contains("\"lines\":"));
        assertTrue(payload.contains("\"lineId\":\"3001\""));
        assertTrue(payload.contains("\"lineNo\":1"));
        assertFalse(payload.contains("gad10CollectStatus"));

        ArgumentCaptor<LambdaUpdateWrapper> billWrapperCaptor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(billMapper).update(isNull(), billWrapperCaptor.capture());
        assertTrue(hasParam(billWrapperCaptor.getValue(), "PENDING"));

        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_BILL), eq(2001L),
                eq(DormBaseConstants.BIZ_CHANGE_STATUS), beforeCaptor.capture(), afterCaptor.capture(),
                eq(DormFeeConstants.DEFAULT_SYNC_TRIGGER_REASON), eq(2L));
        assertTrue(beforeCaptor.getValue().contains("\"billStatus\":\"CONFIRMED\""));
        assertTrue(beforeCaptor.getValue().contains("\"gad10CollectStatus\":\"PENDING\""));
        assertTrue(afterCaptor.getValue().contains("\"gad10CollectStatus\":\"PENDING\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormFeeConstants.BIZ_BILL), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("PENDING"), eq("PENDING"),
                eq(DormFeeConstants.ACTION_SYNC_TRIGGER), eq(operator),
                eq(DormFeeConstants.DEFAULT_SYNC_TRIGGER_REASON));
        verify(idempotencyGuard).record(eq(DormFeeConstants.BIZ_EXPENSE_SYNC), eq("k"), anyString(),
                eq(6001L), eq(1L), eq(2L));
    }

    @Test
    void trigger_reusesRetryableLogWithAttemptIncrement() {
        when(syncLogMapper.selectList(any())).thenReturn(List.of(
                syncLog(6002L, 1L, 2001L, "PENDING", null, 1)));

        assertEquals("6002", service.trigger(triggerRequest(2001L), "k"));
        verify(syncLogMapper, never()).insert(any(DormExpenseSyncLog.class));

        ArgumentCaptor<LambdaUpdateWrapper> logWrapperCaptor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(syncLogMapper).update(isNull(), logWrapperCaptor.capture());
        LambdaUpdateWrapper logWrapper = logWrapperCaptor.getValue();
        assertTrue(hasParam(logWrapper, 2));
        assertTrue(hasParam(logWrapper, "PENDING"));
        assertTrue(logWrapper.getSqlSet().contains("payload_snapshot"));
        assertTrue(hasStringParamContaining(logWrapper, "\"billId\":\"2001\"", "\"lines\":", "\"lineNo\":1"));
        verify(billMapper).update(isNull(), any());

        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_BILL), eq(2001L),
                eq(DormBaseConstants.BIZ_CHANGE_STATUS), anyString(), anyString(),
                eq(DormFeeConstants.DEFAULT_SYNC_RE_TRIGGER_REASON), eq(2L));
        verify(auditTrail).logStatus(eq(1L), eq(DormFeeConstants.BIZ_BILL), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("PENDING"), eq("PENDING"),
                eq(DormFeeConstants.ACTION_SYNC_RETRY), eq(operator),
                eq(DormFeeConstants.DEFAULT_SYNC_RE_TRIGGER_REASON));
        verify(idempotencyGuard).record(eq(DormFeeConstants.BIZ_EXPENSE_SYNC), eq("k"), anyString(),
                eq(6002L), eq(1L), eq(2L));

        clearInvocations(syncLogMapper, billMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(syncLogMapper.selectList(any())).thenReturn(List.of(
                syncLog(6002L, 1L, 2001L, "FAILED", null, 2)));
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "ISSUED", "FAILED", null));

        assertEquals("6002", service.trigger(triggerRequest(2001L), "k"));
        ArgumentCaptor<LambdaUpdateWrapper> retryCaptor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(syncLogMapper).update(isNull(), retryCaptor.capture());
        assertTrue(hasParam(retryCaptor.getValue(), 3));
        verify(auditTrail).logStatus(eq(1L), eq(DormFeeConstants.BIZ_BILL), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("FAILED"), eq("PENDING"),
                eq(DormFeeConstants.ACTION_SYNC_RETRY), eq(operator),
                eq(DormFeeConstants.DEFAULT_SYNC_RE_TRIGGER_REASON));
        verify(idempotencyGuard).record(eq(DormFeeConstants.BIZ_EXPENSE_SYNC), eq("k"), anyString(),
                eq(6002L), eq(1L), eq(2L));
    }

    @Test
    void trigger_guardsReplayCasAndDuplicateKey() {
        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> service.trigger(null, "k")).getMessage());
        DormExpenseSyncTriggerRequest missingCompany = triggerRequest(2001L);
        missingCompany.setCompanyId(null);
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.trigger(missingCompany, "k")).getMessage());
        assertEquals("账单ID不能为空", assertThrows(ServiceException.class,
                () -> service.trigger(triggerRequest(null), "k")).getMessage());

        when(billMapper.selectById(2001L)).thenReturn(null);
        assertEquals("账单不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.trigger(triggerRequest(2001L), "k")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 2L, "CONFIRMED", "PENDING", null));
        assertEquals("账单不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.trigger(triggerRequest(2001L), "k")).getMessage());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "DRAFT", "PENDING", null));
        assertEquals("当前账单状态不允许发起费用归集：DRAFT", assertThrows(ServiceException.class,
                () -> service.trigger(triggerRequest(2001L), "k")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "VOID", "PENDING", null));
        assertEquals("当前账单状态不允许发起费用归集：VOID", assertThrows(ServiceException.class,
                () -> service.trigger(triggerRequest(2001L), "k")).getMessage());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "ISSUED", "SYNCED", 7001L));
        assertEquals("账单费用已归集(GAD-10 SYNCED)，禁止重复发起归集", assertThrows(ServiceException.class,
                () -> service.trigger(triggerRequest(2001L), "k")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "ISSUED", "REVERSED", 7001L));
        assertEquals("账单费用归集已冲销，禁止再次发起归集", assertThrows(ServiceException.class,
                () -> service.trigger(triggerRequest(2001L), "k")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "ISSUED", "OTHER", null));
        assertEquals("当前归集状态不允许发起归集：OTHER", assertThrows(ServiceException.class,
                () -> service.trigger(triggerRequest(2001L), "k")).getMessage());

        for (String status : List.of("CONFIRMED", "ISSUED", "PARTIAL_PAID", "PAID")) {
            when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, status, "PENDING", null));
            assertEquals("6001", service.trigger(triggerRequest(2001L), "k"));
        }
        verify(syncLogMapper, times(4)).insert(any(DormExpenseSyncLog.class));
        verify(billMapper, times(4)).update(isNull(), any());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "CONFIRMED", "PENDING", null));
        when(syncLogMapper.selectList(any())).thenReturn(List.of(
                syncLog(6001L, 1L, 2001L, "SUCCESS", 7001L, 1)));
        assertEquals("费用归集已成功，禁止重复发起归集", assertThrows(ServiceException.class,
                () -> service.trigger(triggerRequest(2001L), "k")).getMessage());
        when(syncLogMapper.selectList(any())).thenReturn(List.of(
                syncLog(6001L, 1L, 2001L, "REVERSED", 7001L, 1)));
        assertEquals("费用归集已冲销，禁止再次发起归集", assertThrows(ServiceException.class,
                () -> service.trigger(triggerRequest(2001L), "k")).getMessage());
        when(syncLogMapper.selectList(any())).thenReturn(List.of(
                syncLog(6001L, 1L, 2001L, "OTHER", null, 1)));
        assertEquals("当前归集交接状态不允许重试：OTHER", assertThrows(ServiceException.class,
                () -> service.trigger(triggerRequest(2001L), "k")).getMessage());
        when(syncLogMapper.selectList(any())).thenReturn(List.of());

        clearInvocations(syncLogMapper, billMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(6001L);
        assertEquals("6001", service.trigger(triggerRequest(2001L), "k2"));
        verify(syncLogMapper, never()).insert(any(DormExpenseSyncLog.class));
        verify(billMapper, never()).update(any(), any());
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);

        when(billMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(syncLogMapper, billMapper, businessHistoryService, auditTrail, idempotencyGuard);
        ServiceException billConflict = assertThrows(ServiceException.class,
                () -> service.trigger(triggerRequest(2001L), "k2"));
        assertTrue(billConflict.getMessage().contains("宿舍费用账单已被他人修改或删除，请刷新后重试"));
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());

        when(billMapper.update(isNull(), any())).thenReturn(1);
        when(syncLogMapper.insert(any(DormExpenseSyncLog.class))).thenThrow(new DuplicateKeyException("dup"));
        clearInvocations(businessHistoryService, auditTrail, idempotencyGuard);
        assertEquals("费用归集交接记录已存在，请刷新后重试", assertThrows(ServiceException.class,
                () -> service.trigger(triggerRequest(2001L), "k2")).getMessage());
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
    }

    @Test
    void retry_incrementsAttemptRefreshesPayloadAndWritesHistoryAudit() {
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "CONFIRMED", "PENDING", null));
        when(syncLogMapper.selectById(6001L)).thenReturn(syncLog(6001L, 1L, 2001L, "PENDING", null, 1));

        service.retry(1L, 6001L, "k");

        ArgumentCaptor<LambdaUpdateWrapper> logWrapperCaptor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(syncLogMapper).update(isNull(), logWrapperCaptor.capture());
        LambdaUpdateWrapper logWrapper = logWrapperCaptor.getValue();
        assertTrue(hasParam(logWrapper, 2));
        assertTrue(hasParam(logWrapper, "PENDING"));
        assertTrue(logWrapper.getSqlSet().contains("payload_snapshot"));
        assertTrue(hasStringParamContaining(logWrapper, "\"billId\":\"2001\"", "\"lines\":", "\"lineNo\":1"));
        verify(billMapper).update(isNull(), any());
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_BILL), eq(2001L),
                eq(DormBaseConstants.BIZ_CHANGE_STATUS), anyString(), anyString(),
                eq(DormFeeConstants.DEFAULT_SYNC_RETRY_REASON), eq(2L));
        verify(auditTrail).logStatus(eq(1L), eq(DormFeeConstants.BIZ_BILL), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("PENDING"), eq("PENDING"),
                eq(DormFeeConstants.ACTION_SYNC_RETRY), eq(operator),
                eq(DormFeeConstants.DEFAULT_SYNC_RETRY_REASON));
        verify(idempotencyGuard).record(eq(DormFeeConstants.BIZ_EXPENSE_SYNC), eq("k"), anyString(),
                eq(6001L), eq(1L), eq(2L));

        clearInvocations(syncLogMapper, billMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(syncLogMapper.selectById(6001L)).thenReturn(syncLog(6001L, 1L, 2001L, "FAILED", null, 2));
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "PARTIAL_PAID", "FAILED", null));

        service.retry(1L, 6001L, "k");
        ArgumentCaptor<LambdaUpdateWrapper> failedCaptor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(syncLogMapper).update(isNull(), failedCaptor.capture());
        assertTrue(hasParam(failedCaptor.getValue(), 3));
        verify(auditTrail).logStatus(eq(1L), eq(DormFeeConstants.BIZ_BILL), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("FAILED"), eq("PENDING"),
                eq(DormFeeConstants.ACTION_SYNC_RETRY), eq(operator),
                eq(DormFeeConstants.DEFAULT_SYNC_RETRY_REASON));
    }

    @Test
    void retry_guardsReplayAndCas() {
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.retry(null, 6001L, "k")).getMessage());
        assertEquals("归集交接记录ID不能为空", assertThrows(ServiceException.class,
                () -> service.retry(1L, null, "k")).getMessage());

        when(syncLogMapper.selectById(6001L)).thenReturn(null);
        assertEquals("归集交接记录不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.retry(1L, 6001L, "k")).getMessage());
        when(syncLogMapper.selectById(6001L)).thenReturn(syncLog(6001L, 2L, 2001L, "PENDING", null, 1));
        assertEquals("归集交接记录不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.retry(1L, 6001L, "k")).getMessage());

        when(syncLogMapper.selectById(6001L)).thenReturn(syncLog(6001L, 1L, 2001L, "SUCCESS", 7001L, 1));
        assertEquals("归集已成功，无需重试", assertThrows(ServiceException.class,
                () -> service.retry(1L, 6001L, "k")).getMessage());
        when(syncLogMapper.selectById(6001L)).thenReturn(syncLog(6001L, 1L, 2001L, "REVERSED", 7001L, 1));
        assertEquals("归集已冲销，禁止重试", assertThrows(ServiceException.class,
                () -> service.retry(1L, 6001L, "k")).getMessage());
        when(syncLogMapper.selectById(6001L)).thenReturn(syncLog(6001L, 1L, 2001L, "OTHER", null, 1));
        assertEquals("当前归集状态不允许重试：OTHER", assertThrows(ServiceException.class,
                () -> service.retry(1L, 6001L, "k")).getMessage());

        when(syncLogMapper.selectById(6001L)).thenReturn(syncLog(6001L, 1L, 2001L, "PENDING", null, 1));
        when(billMapper.selectById(2001L)).thenReturn(null);
        assertEquals("账单不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.retry(1L, 6001L, "k")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "DRAFT", "PENDING", null));
        assertEquals("当前账单状态不允许重试费用归集：DRAFT", assertThrows(ServiceException.class,
                () -> service.retry(1L, 6001L, "k")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "ISSUED", "SYNCED", 7001L));
        assertEquals("账单费用已归集成功，禁止重试", assertThrows(ServiceException.class,
                () -> service.retry(1L, 6001L, "k")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "ISSUED", "REVERSED", 7001L));
        assertEquals("账单费用归集已冲销，禁止重试", assertThrows(ServiceException.class,
                () -> service.retry(1L, 6001L, "k")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "ISSUED", "OTHER", null));
        assertEquals("账单当前归集状态不允许重试：OTHER", assertThrows(ServiceException.class,
                () -> service.retry(1L, 6001L, "k")).getMessage());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "ISSUED", "FAILED", null));
        clearInvocations(syncLogMapper, billMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(6001L);
        service.retry(1L, 6001L, "k2");
        verify(syncLogMapper, never()).update(any(), any());
        verify(billMapper, never()).update(any(), any());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);

        when(syncLogMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(billMapper, businessHistoryService, auditTrail, idempotencyGuard);
        ServiceException logConflict = assertThrows(ServiceException.class,
                () -> service.retry(1L, 6001L, "k2"));
        assertTrue(logConflict.getMessage().contains("宿舍费用归集交接记录已被他人修改或删除，请刷新后重试"));
        verify(billMapper, never()).update(any(), any());
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());

        when(syncLogMapper.update(isNull(), any())).thenReturn(1);
        when(billMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(businessHistoryService, auditTrail, idempotencyGuard);
        ServiceException billConflict = assertThrows(ServiceException.class,
                () -> service.retry(1L, 6001L, "k2"));
        assertTrue(billConflict.getMessage().contains("宿舍费用账单已被他人修改或删除，请刷新后重试"));
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void markSuccess_writesBackSyncedAndIsIdempotent() {
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "CONFIRMED", "PENDING", null));
        when(syncLogMapper.selectById(6001L)).thenReturn(syncLog(6001L, 1L, 2001L, "PENDING", null, 1));

        service.markSuccess(1L, 6001L, successRequest(7001L, null), "k");

        ArgumentCaptor<LambdaUpdateWrapper> logWrapperCaptor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(syncLogMapper).update(isNull(), logWrapperCaptor.capture());
        LambdaUpdateWrapper logWrapper = logWrapperCaptor.getValue();
        assertTrue(logWrapper.getSqlSet().contains("sync_status"));
        assertTrue(logWrapper.getSqlSet().contains("target_record_id"));
        assertTrue(logWrapper.getSqlSet().contains("result_message"));
        assertTrue(logWrapper.getSqlSet().contains("last_attempt_at"));
        assertTrue(hasParam(logWrapper, 7001L));
        assertTrue(hasParam(logWrapper, "SUCCESS"));

        ArgumentCaptor<LambdaUpdateWrapper> billWrapperCaptor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(billMapper).update(isNull(), billWrapperCaptor.capture());
        LambdaUpdateWrapper billWrapper = billWrapperCaptor.getValue();
        assertTrue(billWrapper.getSqlSet().contains("gad10_collect_status"));
        assertTrue(billWrapper.getSqlSet().contains("gad10_expense_id"));
        assertTrue(billWrapper.getSqlSet().contains("gad10_synced_at"));
        assertTrue(hasParam(billWrapper, "SYNCED"));
        assertTrue(hasParam(billWrapper, 7001L));

        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_BILL), eq(2001L),
                eq(DormBaseConstants.BIZ_CHANGE_STATUS), beforeCaptor.capture(), afterCaptor.capture(),
                eq("SUCCESS"), eq(2L));
        assertTrue(beforeCaptor.getValue().contains("\"gad10CollectStatus\":\"PENDING\""));
        assertTrue(beforeCaptor.getValue().contains("\"gad10ExpenseId\":null"));
        String after = afterCaptor.getValue();
        assertTrue(after.contains("\"gad10CollectStatus\":\"SYNCED\""));
        assertTrue(after.contains("\"gad10ExpenseId\":\"7001\""));
        assertTrue(after.contains("\"gad10SyncedAt\":"));
        verify(auditTrail).logStatus(eq(1L), eq(DormFeeConstants.BIZ_BILL), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("PENDING"), eq("SYNCED"),
                eq(DormFeeConstants.ACTION_SYNC_SUCCESS), eq(operator), eq("SUCCESS"));
        verify(idempotencyGuard).record(eq(DormFeeConstants.BIZ_EXPENSE_SYNC), eq("k"), anyString(),
                eq(6001L), eq(1L), eq(2L));

        clearInvocations(syncLogMapper, billMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(syncLogMapper.selectById(6001L)).thenReturn(syncLog(6001L, 1L, 2001L, "FAILED", null, 2));
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "PARTIAL_PAID", "FAILED", null));
        service.markSuccess(1L, 6001L, successRequest(7002L, " 已生成费用单 "), "k");

        ArgumentCaptor<LambdaUpdateWrapper> customLogCaptor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(syncLogMapper).update(isNull(), customLogCaptor.capture());
        assertTrue(hasParam(customLogCaptor.getValue(), "已生成费用单"));
        assertTrue(hasParam(customLogCaptor.getValue(), 7002L));
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_BILL), eq(2001L),
                eq(DormBaseConstants.BIZ_CHANGE_STATUS), anyString(), anyString(),
                eq("已生成费用单"), eq(2L));
        verify(auditTrail).logStatus(eq(1L), eq(DormFeeConstants.BIZ_BILL), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("FAILED"), eq("SYNCED"),
                eq(DormFeeConstants.ACTION_SYNC_SUCCESS), eq(operator), eq("已生成费用单"));
        verify(idempotencyGuard).record(eq(DormFeeConstants.BIZ_EXPENSE_SYNC), eq("k"), anyString(),
                eq(6001L), eq(1L), eq(2L));
    }

    @Test
    void markSuccess_guardsAndIdempotentReturn() {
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
                () -> service.markSuccess(1L, 6001L, successRequest(7001L, "x".repeat(2001)), "k")).getMessage());

        when(syncLogMapper.selectById(6001L)).thenReturn(null);
        assertEquals("归集交接记录不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L, successRequest(7001L, null), "k")).getMessage());
        when(syncLogMapper.selectById(6001L)).thenReturn(syncLog(6001L, 2L, 2001L, "PENDING", null, 1));
        assertEquals("归集交接记录不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L, successRequest(7001L, null), "k")).getMessage());

        when(syncLogMapper.selectById(6001L)).thenReturn(syncLog(6001L, 1L, 2001L, "REVERSED", 7001L, 1));
        assertEquals("归集记录已冲销，不允许标记成功", assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L, successRequest(7001L, null), "k")).getMessage());

        when(syncLogMapper.selectById(6001L)).thenReturn(syncLog(6001L, 1L, 2001L, "SUCCESS", 7001L, 1));
        assertEquals("归集记录已成功并绑定其他目标记录，禁止重复登记", assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L, successRequest(7002L, null), "k")).getMessage());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "CONFIRMED", "PENDING", null));
        assertEquals("账单归集状态与成功回写不一致，请先核对", assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L, successRequest(7001L, null), "k")).getMessage());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "CONFIRMED", "SYNCED", 7001L));
        clearInvocations(syncLogMapper, billMapper, businessHistoryService, auditTrail, idempotencyGuard);
        service.markSuccess(1L, 6001L, successRequest(7001L, null), "k");
        verify(syncLogMapper, never()).update(any(), any());
        verify(billMapper, never()).update(any(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());

        when(syncLogMapper.selectById(6001L)).thenReturn(syncLog(6001L, 1L, 2001L, "OTHER", null, 1));
        assertEquals("当前归集状态不允许标记成功：OTHER", assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L, successRequest(7001L, null), "k")).getMessage());

        when(syncLogMapper.selectById(6001L)).thenReturn(syncLog(6001L, 1L, 2001L, "PENDING", null, 1));
        when(billMapper.selectById(2001L)).thenReturn(null);
        assertEquals("账单不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L, successRequest(7001L, null), "k")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "DRAFT", "PENDING", null));
        assertEquals("当前账单状态不允许回写归集结果：DRAFT", assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L, successRequest(7001L, null), "k")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "ISSUED", "REVERSED", 7001L));
        assertEquals("账单费用归集已冲销，不允许标记成功", assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L, successRequest(7001L, null), "k")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "ISSUED", "SYNCED", 7001L));
        assertEquals("账单费用已归集成功，不允许重复标记成功", assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L, successRequest(7001L, null), "k")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "ISSUED", "OTHER", null));
        assertEquals("账单当前归集状态不允许标记成功：OTHER", assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L, successRequest(7001L, null), "k")).getMessage());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "ISSUED", "PENDING", null));
        clearInvocations(syncLogMapper, billMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(6001L);
        service.markSuccess(1L, 6001L, successRequest(7001L, null), "k2");
        verify(syncLogMapper, never()).update(any(), any());
        verify(billMapper, never()).update(any(), any());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);

        when(syncLogMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(billMapper, businessHistoryService, auditTrail, idempotencyGuard);
        ServiceException logConflict = assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L, successRequest(7001L, null), "k2"));
        assertTrue(logConflict.getMessage().contains("宿舍费用归集交接记录已被他人修改或删除，请刷新后重试"));
        verify(billMapper, never()).update(any(), any());
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());

        when(syncLogMapper.update(isNull(), any())).thenReturn(1);
        when(billMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(businessHistoryService, auditTrail, idempotencyGuard);
        ServiceException billConflict = assertThrows(ServiceException.class,
                () -> service.markSuccess(1L, 6001L, successRequest(7001L, null), "k2"));
        assertTrue(billConflict.getMessage().contains("宿舍费用账单已被他人修改或删除，请刷新后重试"));
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void markFailed_writesBackFailedAndGuards() {
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "CONFIRMED", "PENDING", null));
        when(syncLogMapper.selectById(6001L)).thenReturn(syncLog(6001L, 1L, 2001L, "PENDING", null, 1));

        service.markFailed(1L, 6001L, failRequest(" GAD-10 超时 "), "k");

        ArgumentCaptor<LambdaUpdateWrapper> logWrapperCaptor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(syncLogMapper).update(isNull(), logWrapperCaptor.capture());
        LambdaUpdateWrapper logWrapper = logWrapperCaptor.getValue();
        assertTrue(logWrapper.getSqlSet().contains("sync_status"));
        assertTrue(logWrapper.getSqlSet().contains("result_message"));
        assertTrue(hasParam(logWrapper, "FAILED"));
        assertTrue(hasParam(logWrapper, "GAD-10 超时"));
        ArgumentCaptor<LambdaUpdateWrapper> billWrapperCaptor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(billMapper).update(isNull(), billWrapperCaptor.capture());
        assertTrue(billWrapperCaptor.getValue().getSqlSet().contains("gad10_collect_status"));
        assertTrue(hasParam(billWrapperCaptor.getValue(), "FAILED"));

        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_BILL), eq(2001L),
                eq(DormBaseConstants.BIZ_CHANGE_STATUS), anyString(), afterCaptor.capture(),
                eq("GAD-10 超时"), eq(2L));
        assertTrue(afterCaptor.getValue().contains("\"gad10CollectStatus\":\"FAILED\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormFeeConstants.BIZ_BILL), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("PENDING"), eq("FAILED"),
                eq(DormFeeConstants.ACTION_SYNC_FAIL), eq(operator), eq("GAD-10 超时"));
        verify(idempotencyGuard).record(eq(DormFeeConstants.BIZ_EXPENSE_SYNC), eq("k"), anyString(),
                eq(6001L), eq(1L), eq(2L));

        clearInvocations(syncLogMapper, billMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(syncLogMapper.selectById(6001L)).thenReturn(syncLog(6001L, 1L, 2001L, "FAILED", null, 2));
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "ISSUED", "FAILED", null));
        service.markFailed(1L, 6001L, failRequest("再次失败"), "k");
        verify(auditTrail).logStatus(eq(1L), eq(DormFeeConstants.BIZ_BILL), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("FAILED"), eq("FAILED"),
                eq(DormFeeConstants.ACTION_SYNC_FAIL), eq(operator), eq("再次失败"));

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
        assertEquals("归集交接记录不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.markFailed(1L, 6001L, failRequest("x"), "k")).getMessage());
        when(syncLogMapper.selectById(6001L)).thenReturn(syncLog(6001L, 2L, 2001L, "PENDING", null, 1));
        assertEquals("归集交接记录不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.markFailed(1L, 6001L, failRequest("x"), "k")).getMessage());

        when(syncLogMapper.selectById(6001L)).thenReturn(syncLog(6001L, 1L, 2001L, "SUCCESS", 7001L, 1));
        assertEquals("归集记录已成功，不可标记失败", assertThrows(ServiceException.class,
                () -> service.markFailed(1L, 6001L, failRequest("x"), "k")).getMessage());
        when(syncLogMapper.selectById(6001L)).thenReturn(syncLog(6001L, 1L, 2001L, "REVERSED", 7001L, 1));
        assertEquals("归集记录已冲销，不可标记失败", assertThrows(ServiceException.class,
                () -> service.markFailed(1L, 6001L, failRequest("x"), "k")).getMessage());
        when(syncLogMapper.selectById(6001L)).thenReturn(syncLog(6001L, 1L, 2001L, "OTHER", null, 1));
        assertEquals("当前归集状态不允许标记失败：OTHER", assertThrows(ServiceException.class,
                () -> service.markFailed(1L, 6001L, failRequest("x"), "k")).getMessage());

        when(syncLogMapper.selectById(6001L)).thenReturn(syncLog(6001L, 1L, 2001L, "PENDING", null, 1));
        when(billMapper.selectById(2001L)).thenReturn(null);
        assertEquals("账单不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.markFailed(1L, 6001L, failRequest("x"), "k")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "DRAFT", "PENDING", null));
        assertEquals("当前账单状态不允许回写归集结果：DRAFT", assertThrows(ServiceException.class,
                () -> service.markFailed(1L, 6001L, failRequest("x"), "k")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "ISSUED", "REVERSED", 7001L));
        assertEquals("账单费用归集已冲销，不可标记失败", assertThrows(ServiceException.class,
                () -> service.markFailed(1L, 6001L, failRequest("x"), "k")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "ISSUED", "SYNCED", 7001L));
        assertEquals("账单费用已归集成功，不可标记失败", assertThrows(ServiceException.class,
                () -> service.markFailed(1L, 6001L, failRequest("x"), "k")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "ISSUED", "OTHER", null));
        assertEquals("账单当前归集状态不允许标记失败：OTHER", assertThrows(ServiceException.class,
                () -> service.markFailed(1L, 6001L, failRequest("x"), "k")).getMessage());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "ISSUED", "PENDING", null));
        clearInvocations(syncLogMapper, billMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(6001L);
        service.markFailed(1L, 6001L, failRequest("x"), "k2");
        verify(syncLogMapper, never()).update(any(), any());
        verify(billMapper, never()).update(any(), any());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);

        when(syncLogMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(billMapper, businessHistoryService, auditTrail, idempotencyGuard);
        ServiceException logConflict = assertThrows(ServiceException.class,
                () -> service.markFailed(1L, 6001L, failRequest("x"), "k2"));
        assertTrue(logConflict.getMessage().contains("宿舍费用归集交接记录已被他人修改或删除，请刷新后重试"));
        verify(billMapper, never()).update(any(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());

        when(syncLogMapper.update(isNull(), any())).thenReturn(1);
        when(billMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(businessHistoryService, auditTrail, idempotencyGuard);
        ServiceException billConflict = assertThrows(ServiceException.class,
                () -> service.markFailed(1L, 6001L, failRequest("x"), "k2"));
        assertTrue(billConflict.getMessage().contains("宿舍费用账单已被他人修改或删除，请刷新后重试"));
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void reverse_updatesStatusKeepsExpenseLinkAndGuards() {
        DormBill synced = bill(2001L, 1L, "CONFIRMED", "SYNCED", 7001L);
        synced.setGad10SyncedAt(LocalDateTime.of(2026, 1, 2, 10, 0));
        when(billMapper.selectById(2001L)).thenReturn(synced);
        when(syncLogMapper.selectById(6001L)).thenReturn(syncLog(6001L, 1L, 2001L, "SUCCESS", 7001L, 1));

        service.reverse(1L, 6001L, reverseRequest(" 重复记账 "), "k");

        ArgumentCaptor<LambdaUpdateWrapper> logWrapperCaptor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(syncLogMapper).update(isNull(), logWrapperCaptor.capture());
        LambdaUpdateWrapper logWrapper = logWrapperCaptor.getValue();
        assertTrue(logWrapper.getSqlSet().contains("sync_status"));
        assertTrue(logWrapper.getSqlSet().contains("result_message"));
        assertTrue(hasParam(logWrapper, "REVERSED"));
        assertTrue(hasParam(logWrapper, "冲销：重复记账"));

        ArgumentCaptor<LambdaUpdateWrapper> billWrapperCaptor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(billMapper).update(isNull(), billWrapperCaptor.capture());
        LambdaUpdateWrapper billWrapper = billWrapperCaptor.getValue();
        assertTrue(billWrapper.getSqlSet().contains("gad10_collect_status"));
        assertFalse(billWrapper.getSqlSet().contains("gad10_expense_id"));
        assertFalse(billWrapper.getSqlSet().contains("gad10_synced_at"));
        assertTrue(hasParam(billWrapper, "REVERSED"));
        assertFalse(hasParam(billWrapper, 7001L));

        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(businessHistoryService).record(eq(1L), eq(DormBaseConstants.BUSINESS_BILL), eq(2001L),
                eq(DormBaseConstants.BIZ_CHANGE_STATUS), anyString(), afterCaptor.capture(),
                eq("重复记账"), eq(2L));
        String after = afterCaptor.getValue();
        assertTrue(after.contains("\"gad10CollectStatus\":\"REVERSED\""));
        assertTrue(after.contains("\"gad10ExpenseId\":\"7001\""));
        assertTrue(after.contains("\"gad10SyncedAt\":\"2026-01-02 10:00:00\""));
        verify(auditTrail).logStatus(eq(1L), eq(DormFeeConstants.BIZ_BILL), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq("SYNCED"), eq("REVERSED"),
                eq(DormFeeConstants.ACTION_SYNC_REVERSE), eq(operator), eq("重复记账"));
        verify(idempotencyGuard).record(eq(DormFeeConstants.BIZ_EXPENSE_SYNC), eq("k"), anyString(),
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

        when(syncLogMapper.selectById(6001L)).thenReturn(null);
        assertEquals("归集交接记录不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.reverse(1L, 6001L, reverseRequest("x"), "k")).getMessage());
        when(syncLogMapper.selectById(6001L)).thenReturn(syncLog(6001L, 2L, 2001L, "SUCCESS", 7001L, 1));
        assertEquals("归集交接记录不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.reverse(1L, 6001L, reverseRequest("x"), "k")).getMessage());

        when(syncLogMapper.selectById(6001L)).thenReturn(syncLog(6001L, 1L, 2001L, "REVERSED", 7001L, 1));
        assertEquals("归集记录已冲销，不允许重复冲销", assertThrows(ServiceException.class,
                () -> service.reverse(1L, 6001L, reverseRequest("x"), "k")).getMessage());
        when(syncLogMapper.selectById(6001L)).thenReturn(syncLog(6001L, 1L, 2001L, "PENDING", null, 1));
        assertEquals("仅已归集成功（SUCCESS）的交接记录允许冲销，当前状态：PENDING",
                assertThrows(ServiceException.class,
                        () -> service.reverse(1L, 6001L, reverseRequest("x"), "k")).getMessage());

        when(syncLogMapper.selectById(6001L)).thenReturn(syncLog(6001L, 1L, 2001L, "SUCCESS", 7001L, 1));
        when(billMapper.selectById(2001L)).thenReturn(null);
        assertEquals("账单不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.reverse(1L, 6001L, reverseRequest("x"), "k")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "DRAFT", "SYNCED", 7001L));
        assertEquals("当前账单状态不允许冲销费用归集：DRAFT", assertThrows(ServiceException.class,
                () -> service.reverse(1L, 6001L, reverseRequest("x"), "k")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "ISSUED", "REVERSED", 7001L));
        assertEquals("账单费用归集已冲销，不可冲销", assertThrows(ServiceException.class,
                () -> service.reverse(1L, 6001L, reverseRequest("x"), "k")).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "ISSUED", "PENDING", null));
        assertEquals("账单当前归集状态不允许冲销：PENDING", assertThrows(ServiceException.class,
                () -> service.reverse(1L, 6001L, reverseRequest("x"), "k")).getMessage());

        when(billMapper.selectById(2001L)).thenReturn(synced);
        clearInvocations(syncLogMapper, billMapper, businessHistoryService, auditTrail, idempotencyGuard);
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(6001L);
        service.reverse(1L, 6001L, reverseRequest("x"), "k2");
        verify(syncLogMapper, never()).update(any(), any());
        verify(billMapper, never()).update(any(), any());
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);

        when(syncLogMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(billMapper, businessHistoryService, auditTrail, idempotencyGuard);
        ServiceException logConflict = assertThrows(ServiceException.class,
                () -> service.reverse(1L, 6001L, reverseRequest("x"), "k2"));
        assertTrue(logConflict.getMessage().contains("宿舍费用归集交接记录已被他人修改或删除，请刷新后重试"));
        verify(billMapper, never()).update(any(), any());
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());

        when(syncLogMapper.update(isNull(), any())).thenReturn(1);
        when(billMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(businessHistoryService, auditTrail, idempotencyGuard);
        ServiceException billConflict = assertThrows(ServiceException.class,
                () -> service.reverse(1L, 6001L, reverseRequest("x"), "k2"));
        assertTrue(billConflict.getMessage().contains("宿舍费用账单已被他人修改或删除，请刷新后重试"));
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    void check_readOnlyReconciliationAndDifferences() {
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.check(null, 2001L)).getMessage());
        assertEquals("账单ID不能为空", assertThrows(ServiceException.class,
                () -> service.check(1L, null)).getMessage());

        when(billMapper.selectById(2001L)).thenReturn(null);
        assertEquals("账单不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.check(1L, 2001L)).getMessage());
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 2L, "CONFIRMED", "PENDING", null));
        assertEquals("账单不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.check(1L, 2001L)).getMessage());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "CONFIRMED", "SYNCED", 7001L));
        when(syncLogMapper.selectList(any())).thenReturn(List.of(
                syncLog(6001L, 1L, 2001L, "SUCCESS", 7001L, 1)));
        DormExpenseSyncCheckVO consistent = service.check(1L, 2001L);
        assertTrue(consistent.getConsistent());
        assertTrue(consistent.getDifferences().isEmpty());
        assertEquals("2001", consistent.getBillId());
        assertEquals("GAD-DB000001", consistent.getBillNo());
        assertEquals("SYNCED", consistent.getBillCollectStatus());
        assertEquals("7001", consistent.getGad10ExpenseId());
        assertEquals("6001", consistent.getSyncLogId());
        assertEquals("GAD-DORM-BILL-2001", consistent.getSyncKey());
        assertEquals("SUCCESS", consistent.getSyncStatus());
        assertEquals("7001", consistent.getTargetRecordId());
        assertEquals(1, consistent.getAttemptCount());
        assertNotNull(consistent.getCheckedAt());
        verify(syncLogMapper, never()).insert(any(DormExpenseSyncLog.class));
        verify(syncLogMapper, never()).update(any(), any());
        verify(syncLogMapper, never()).delete(any());
        verify(billMapper, never()).update(any(), any());
        verify(businessHistoryService, never()).record(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any());

        when(syncLogMapper.selectList(any())).thenReturn(List.of());
        DormExpenseSyncCheckVO missingLogInconsistent = service.check(1L, 2001L);
        assertFalse(missingLogInconsistent.getConsistent());
        assertEquals(List.of(
                "账单归集状态为 SYNCED，但缺少对应的归集交接记录",
                "账单已绑定 GAD-10 记录ID 7001，但缺少对应的归集交接记录"),
                missingLogInconsistent.getDifferences());
        assertNull(missingLogInconsistent.getSyncLogId());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "CONFIRMED", "PENDING", null));
        DormExpenseSyncCheckVO missingLogPending = service.check(1L, 2001L);
        assertTrue(missingLogPending.getConsistent());
        assertTrue(missingLogPending.getDifferences().isEmpty());

        when(syncLogMapper.selectList(any())).thenReturn(List.of(
                syncLog(6001L, 1L, 2001L, "SUCCESS", 7001L, 1)));
        DormExpenseSyncCheckVO statusMismatch = service.check(1L, 2001L);
        assertFalse(statusMismatch.getConsistent());
        assertEquals(List.of(
                "账单归集状态(PENDING)与交接记录状态(SUCCESS)不一致，期望账单归集状态为 SYNCED",
                "交接记录目标记录ID(7001)与账单 GAD-10 记录ID(null)不一致"),
                statusMismatch.getDifferences());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "CONFIRMED", "SYNCED", 7001L));
        when(syncLogMapper.selectList(any())).thenReturn(List.of(
                syncLog(6001L, 1L, 2001L, "SUCCESS", 7002L, 1)));
        DormExpenseSyncCheckVO targetMismatch = service.check(1L, 2001L);
        assertEquals(List.of("交接记录目标记录ID(7002)与账单 GAD-10 记录ID(7001)不一致"),
                targetMismatch.getDifferences());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "CONFIRMED", "SYNCED", null));
        when(syncLogMapper.selectList(any())).thenReturn(List.of(
                syncLog(6001L, 1L, 2001L, "SUCCESS", null, 1)));
        DormExpenseSyncCheckVO successWithoutTarget = service.check(1L, 2001L);
        assertEquals(List.of("归集交接记录已成功但缺少目标记录ID"), successWithoutTarget.getDifferences());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "CONFIRMED", "SYNCED", 7001L));
        when(syncLogMapper.selectList(any())).thenReturn(List.of(
                syncLog(6001L, 1L, 2001L, "REVERSED", 7001L, 1)));
        DormExpenseSyncCheckVO reversedButSynced = service.check(1L, 2001L);
        assertEquals(2, reversedButSynced.getDifferences().size());
        assertTrue(reversedButSynced.getDifferences().contains(
                "账单归集状态(SYNCED)与交接记录状态(REVERSED)不一致，期望账单归集状态为 REVERSED"));
        assertTrue(reversedButSynced.getDifferences().contains(
                "交接记录已冲销(REVERSED)，但账单归集状态仍为 SYNCED"));

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "CONFIRMED", "PENDING", null));
        when(syncLogMapper.selectList(any())).thenReturn(List.of(
                syncLog(6001L, 1L, 2001L, "OTHER", null, 1)));
        DormExpenseSyncCheckVO unknownStatus = service.check(1L, 2001L);
        assertEquals(List.of("归集交接记录状态异常：OTHER"), unknownStatus.getDifferences());

        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "CONFIRMED", "SYNCED", 7001L));
        when(syncLogMapper.selectList(any())).thenReturn(List.of(
                syncLog(6001L, 1L, 9999L, "SUCCESS", 7001L, 1)));
        DormExpenseSyncCheckVO wrongBillId = service.check(1L, 2001L);
        assertEquals(List.of("交接记录关联账单ID(9999)与当前账单ID(2001)不一致"),
                wrongBillId.getDifferences());

        when(syncLogMapper.selectList(any())).thenReturn(List.of(
                syncLog(6001L, 2L, 2001L, "SUCCESS", 7001L, 1)));
        DormExpenseSyncCheckVO wrongCompany = service.check(1L, 2001L);
        assertEquals(List.of("交接记录所属公司(2)与当前公司(1)不一致"), wrongCompany.getDifferences());
    }

    @Test
    void pageAndDetail_enforceCompanyAndFormatVO() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> service.page(null)).getMessage());

        DormExpenseSyncLogQuery missingCompany = new DormExpenseSyncLogQuery();
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.page(missingCompany)).getMessage());

        DormExpenseSyncLogQuery badStatus = new DormExpenseSyncLogQuery();
        badStatus.setCompanyId(1L);
        badStatus.setSyncStatus("X");
        assertEquals("交接状态不正确：X", assertThrows(ServiceException.class,
                () -> service.page(badStatus)).getMessage());

        DormExpenseSyncLogQuery badPeriod = new DormExpenseSyncLogQuery();
        badPeriod.setCompanyId(1L);
        badPeriod.setBillingPeriod("2026-6");
        assertEquals("账期格式不正确，应为 YYYY-MM：2026-6", assertThrows(ServiceException.class,
                () -> service.page(badPeriod)).getMessage());

        DormExpenseSyncLogQuery badBill = new DormExpenseSyncLogQuery();
        badBill.setCompanyId(1L);
        badBill.setBillId(0L);
        assertEquals("账单ID格式不正确", assertThrows(ServiceException.class,
                () -> service.page(badBill)).getMessage());

        DormExpenseSyncLogQuery query = new DormExpenseSyncLogQuery();
        query.setCompanyId(1L);
        query.setBillId(2001L);
        query.setSyncStatus("pending");
        query.setKeyword(" GAD ");
        Page<DormExpenseSyncLog> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(syncLog(6001L, 1L, 2001L, "PENDING", null, 1)));
        when(syncLogMapper.selectPage(any(), any())).thenReturn(page);

        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        DormExpenseSyncLogVO vo = result.getRecords().get(0);
        assertEquals("6001", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("2001", vo.getBillId());
        assertEquals("GAD-DORM-BILL-2001", vo.getSyncKey());
        assertEquals("GAD-10", vo.getTargetModule());
        assertNull(vo.getTargetRecordId());
        assertEquals("{\"billId\":\"2001\"}", vo.getPayloadSnapshot());
        assertEquals("PENDING", vo.getSyncStatus());
        assertEquals(1, vo.getAttemptCount());
        assertEquals("2026-01-01 09:00:00", vo.getLastAttemptAt());
        assertNull(vo.getResultMessage());
        assertEquals("2026-01-01 09:00:00", vo.getCreatedAt());
        assertEquals("2026-01-02 09:00:00", vo.getUpdatedAt());
        verify(syncLogMapper).selectPage(any(), any());

        when(syncLogMapper.selectPage(any(), any())).thenReturn(null);
        var empty = service.page(query);
        assertTrue(empty.getRecords().isEmpty());
        assertEquals(0L, empty.getTotal());

        clearInvocations(syncLogMapper, billMapper);
        when(billMapper.selectById(2001L)).thenReturn(bill(2001L, 1L, "CONFIRMED", "PENDING", null));
        when(billMapper.selectList(any())).thenReturn(List.of(
                bill(2001L, 1L, "CONFIRMED", "PENDING", null)));
        when(syncLogMapper.selectPage(any(), any())).thenReturn(page);
        DormExpenseSyncLogQuery periodQuery = new DormExpenseSyncLogQuery();
        periodQuery.setCompanyId(1L);
        periodQuery.setBillingPeriod("2026-06");
        assertEquals(1, service.page(periodQuery).getRecords().size());
        verify(billMapper).selectList(any());
        verify(syncLogMapper).selectPage(any(), any());

        clearInvocations(syncLogMapper, billMapper);
        when(billMapper.selectList(any())).thenReturn(List.of());
        var periodEmpty = service.page(periodQuery);
        assertTrue(periodEmpty.getRecords().isEmpty());
        assertEquals(0L, periodEmpty.getTotal());
        verify(syncLogMapper, never()).selectPage(any(), any());

        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.detail(null, 6001L)).getMessage());
        assertEquals("归集交接记录ID不能为空", assertThrows(ServiceException.class,
                () -> service.detail(1L, null)).getMessage());
        when(syncLogMapper.selectById(6001L)).thenReturn(null);
        assertEquals("归集交接记录不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 6001L)).getMessage());
        when(syncLogMapper.selectById(6001L)).thenReturn(syncLog(6001L, 2L, 2001L, "PENDING", null, 1));
        assertEquals("归集交接记录不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 6001L)).getMessage());
        when(syncLogMapper.selectById(6001L)).thenReturn(syncLog(6001L, 1L, 2001L, "SUCCESS", 7001L, 2));
        DormExpenseSyncLogVO detail = service.detail(1L, 6001L);
        assertEquals("6001", detail.getId());
        assertEquals("SUCCESS", detail.getSyncStatus());
        assertEquals("7001", detail.getTargetRecordId());
        assertEquals(2, detail.getAttemptCount());
    }
}
