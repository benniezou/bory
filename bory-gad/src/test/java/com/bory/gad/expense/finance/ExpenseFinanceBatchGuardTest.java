package com.bory.gad.expense.finance;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.expense.bill.domain.ExpenseBill;
import com.bory.gad.expense.bill.mapper.ExpenseBillMapper;
import com.bory.gad.expense.finance.constants.ExpenseFinanceConstants;
import com.bory.gad.expense.finance.domain.ExpenseFinanceBatch;
import com.bory.gad.expense.finance.domain.ExpenseFinanceBatchLine;
import com.bory.gad.expense.finance.dto.ExpenseFinanceBatchQuery;
import com.bory.gad.expense.finance.dto.ExpenseFinanceBatchRequest;
import com.bory.gad.expense.finance.dto.ExpenseFinanceBatchResultRequest;
import com.bory.gad.expense.finance.mapper.ExpenseFinanceBatchLineMapper;
import com.bory.gad.expense.finance.mapper.ExpenseFinanceBatchMapper;
import com.bory.gad.expense.finance.service.impl.ExpenseFinanceBatchServiceImpl;
import com.bory.gad.expense.finance.service.impl.ExpenseFinanceBatchTxService;
import com.bory.gad.expense.finance.vo.ExpenseFinanceBatchVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.time.LocalDate;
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
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 财务交接批次守卫（GAD-10 批次8C）：
 * 发号 GAD_EXPENSE_FINANCE_BATCH 拒绝手工批次号、日期/期间/币种必填、金额非负 6 位小数且 gross=net+tax；
 * 仅 CREATED 可改且已有明细时禁止改币种/手工改金额；校验复核明细/费用单一致性并要求 PENDING；
 * 发送 READY→SENDING 固化 external_batch_id（FIN-），FAILED/PARTIAL_FAILED 重试复用原 external_batch_id；
 * 结果回写仅 SENDING，外部批次ID不可变更、完成时间不早于发送时间、失败必填错误说明、摘要需合法 JSON；
 * 取消仅 CREATED/VALIDATING/READY，SUCCESS/CANCELLED 终态；公司隔离、幂等回放、审计与 CAS 守卫。
 */
class ExpenseFinanceBatchGuardTest extends ExpenseFinanceGuardTestBase {

    private static final String BIZ = ExpenseFinanceConstants.BIZ_FINANCE_BATCH;

    private ExpenseFinanceBatchMapper batchMapper;
    private ExpenseFinanceBatchLineMapper lineMapper;
    private ExpenseBillMapper billMapper;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private BusinessNumberGenerator numberGenerator;
    private ExpenseFinanceBatchServiceImpl service;

    @BeforeEach
    void setUp() {
        batchMapper = mock(ExpenseFinanceBatchMapper.class);
        lineMapper = mock(ExpenseFinanceBatchLineMapper.class);
        billMapper = mock(ExpenseBillMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        ExpenseFinanceBatchTxService realTx = new ExpenseFinanceBatchTxService(batchMapper,
                auditTrail, idempotencyGuard, numberGenerator);
        service = new ExpenseFinanceBatchServiceImpl(realTx, batchMapper, lineMapper, billMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(numberGenerator.next("GAD_EXPENSE_FINANCE_BATCH", null)).thenReturn("GAD-EFB000001");
        when(batchMapper.insert(any(ExpenseFinanceBatch.class))).thenAnswer(invocation -> {
            ExpenseFinanceBatch entity = invocation.getArgument(0);
            entity.setId(5001L);
            return 1;
        });
        when(batchMapper.update(isNull(), any())).thenReturn(1);
        when(lineMapper.selectCount(any())).thenReturn(0L);
        when(lineMapper.selectList(any())).thenReturn(List.of());
    }

    private static ExpenseFinanceBatchRequest request() {
        ExpenseFinanceBatchRequest request = new ExpenseFinanceBatchRequest();
        request.setCompanyId(1L);
        request.setBatchDate(LocalDate.of(2026, 1, 31));
        request.setAccountingPeriod("2026-01");
        request.setCurrencyCode("cny");
        request.setTotalNetAmount(new BigDecimal("100"));
        request.setTotalTaxAmount(new BigDecimal("6"));
        request.setTotalGrossAmount(new BigDecimal("106"));
        return request;
    }

    private static ExpenseFinanceBatch batch(long id, long companyId, String status) {
        ExpenseFinanceBatch batch = new ExpenseFinanceBatch();
        batch.setId(id);
        batch.setCompanyId(companyId);
        batch.setBatchNo("GAD-EFB000001");
        batch.setBatchDate(LocalDate.of(2026, 1, 31));
        batch.setAccountingPeriod("2026-01");
        batch.setCurrencyCode("CNY");
        batch.setDocumentCount(1);
        batch.setTotalNetAmount(new BigDecimal("100.000000"));
        batch.setTotalTaxAmount(new BigDecimal("6.000000"));
        batch.setTotalGrossAmount(new BigDecimal("106.000000"));
        batch.setBatchStatus(status);
        batch.setCreatedBy(2L);
        batch.setCreatedAt(LocalDateTime.of(2026, 1, 31, 9, 0));
        batch.setUpdatedAt(LocalDateTime.of(2026, 1, 31, 9, 0));
        return batch;
    }

    private static ExpenseBill bill(long id, long companyId, String status, String currency) {
        ExpenseBill bill = new ExpenseBill();
        bill.setId(id);
        bill.setCompanyId(companyId);
        bill.setExpenseNo("GAD-EXP-000001");
        bill.setExpenseStatus(status);
        bill.setCurrencyCode(currency);
        bill.setNetAmount(new BigDecimal("100"));
        bill.setTaxAmount(new BigDecimal("6"));
        bill.setGrossAmount(new BigDecimal("106"));
        return bill;
    }

    private static ExpenseFinanceBatchLine line(long id, long batchId, long expenseId, long billId,
                                                String currency, String status) {
        ExpenseFinanceBatchLine line = new ExpenseFinanceBatchLine();
        line.setId(id);
        line.setBatchId(batchId);
        line.setExpenseId(expenseId);
        line.setExpenseNoSnapshot("GAD-EXP-000001");
        line.setLineAmount(new BigDecimal("106"));
        line.setCurrencyCode(currency);
        line.setLineStatus(status);
        return line;
    }

    private static void assertServiceMessage(String expected, org.junit.jupiter.api.function.Executable call) {
        ServiceException ex = assertThrows(ServiceException.class, call);
        assertTrue(ex.getMessage().contains(expected), "实际消息：" + ex.getMessage());
    }

    @Test
    void create_generatesBatchNoAndAudits() {
        String id = service.create(request(), "k");
        assertEquals("5001", id);
        ArgumentCaptor<ExpenseFinanceBatch> captor = ArgumentCaptor.forClass(ExpenseFinanceBatch.class);
        verify(batchMapper).insert(captor.capture());
        ExpenseFinanceBatch saved = captor.getValue();
        assertEquals("GAD-EFB000001", saved.getBatchNo());
        assertEquals("CREATED", saved.getBatchStatus());
        assertEquals(0, saved.getDocumentCount());
        assertEquals("CNY", saved.getCurrencyCode());
        assertEquals("2026-01", saved.getAccountingPeriod());
        assertEquals(LocalDate.of(2026, 1, 31), saved.getBatchDate());
        assertEquals(0, new BigDecimal("100.000000").compareTo(saved.getTotalNetAmount()));
        assertEquals(0, new BigDecimal("6.000000").compareTo(saved.getTotalTaxAmount()));
        assertEquals(0, new BigDecimal("106.000000").compareTo(saved.getTotalGrossAmount()));
        assertEquals(2L, saved.getCreatedBy());
        assertNotNull(saved.getCreatedAt());
        assertNull(saved.getExternalBatchId());
        verify(numberGenerator).next("GAD_EXPENSE_FINANCE_BATCH", null);
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(5001L), eq(StatusLog.DIM_BUSINESS),
                isNull(), eq("CREATED"), eq("CREATE"), eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(5001L), eq(1L), eq(2L));
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }

    @Test
    void create_rejectsManualBatchNo() {
        ExpenseFinanceBatchRequest request = request();
        request.setBatchNo("GAD-EFB999999");
        assertServiceMessage("交接批次号由系统生成，不允许手工指定",
                () -> service.create(request, "k"));
        verifyNoInteractions(batchMapper);
    }

    @Test
    void create_requiresBatchDateAndPeriodAndCurrency() {
        ExpenseFinanceBatchRequest noDate = request();
        noDate.setBatchDate(null);
        assertServiceMessage("交接日期不能为空", () -> service.create(noDate, "k"));

        ExpenseFinanceBatchRequest noPeriod = request();
        noPeriod.setAccountingPeriod("  ");
        assertServiceMessage("财务期间不能为空", () -> service.create(noPeriod, "k"));

        ExpenseFinanceBatchRequest noCurrency = request();
        noCurrency.setCurrencyCode(null);
        assertServiceMessage("交接币种不能为空", () -> service.create(noCurrency, "k"));

        ExpenseFinanceBatchRequest badCurrency = request();
        badCurrency.setCurrencyCode("12");
        assertServiceMessage("交接币种必须为 3 位大写字母代码",
                () -> service.create(badCurrency, "k"));
    }

    @Test
    void create_rejectsNegativeAmountAndUnbalancedAmountAndExcessScale() {
        ExpenseFinanceBatchRequest negative = request();
        negative.setTotalNetAmount(new BigDecimal("-1"));
        negative.setTotalGrossAmount(new BigDecimal("5"));
        assertServiceMessage("未税金额不能为负数", () -> service.create(negative, "k"));

        ExpenseFinanceBatchRequest unbalanced = request();
        unbalanced.setTotalGrossAmount(new BigDecimal("107"));
        assertServiceMessage("交接批次含税金额必须等于不含税金额与税额之和",
                () -> service.create(unbalanced, "k"));

        ExpenseFinanceBatchRequest excessScale = request();
        excessScale.setTotalNetAmount(new BigDecimal("100.1234567"));
        assertServiceMessage("未税金额小数位超长，最多 6 位",
                () -> service.create(excessScale, "k"));
    }

    @Test
    void create_defaultsNullAmountsToZero() {
        ExpenseFinanceBatchRequest request = request();
        request.setTotalNetAmount(null);
        request.setTotalTaxAmount(null);
        request.setTotalGrossAmount(null);
        assertEquals("5001", service.create(request, "k"));
        ArgumentCaptor<ExpenseFinanceBatch> captor = ArgumentCaptor.forClass(ExpenseFinanceBatch.class);
        verify(batchMapper).insert(captor.capture());
        assertEquals(0, BigDecimal.ZERO.compareTo(captor.getValue().getTotalGrossAmount()));
    }

    @Test
    void create_replaysIdempotentResultAndTranslatesDuplicateKey() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(5001L);
        assertEquals("5001", service.create(request(), "k"));
        verify(numberGenerator, never()).next(anyString(), any());
        verify(batchMapper, never()).insert(any(ExpenseFinanceBatch.class));

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(batchMapper.insert(any(ExpenseFinanceBatch.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        assertServiceMessage("财务交接批次号已存在", () -> service.create(request(), "k"));
    }

    @Test
    void update_requiresCreatedStatusAndRejectsManualChangesWhenLinesExist() {
        ExpenseFinanceBatch ready = batch(5001L, 1L, "READY");
        when(batchMapper.selectById(5001L)).thenReturn(ready);
        assertServiceMessage("仅 CREATED 状态批次允许修改，当前状态：READY",
                () -> service.update(5001L, request(), "k"));

        ExpenseFinanceBatch created = batch(5001L, 1L, "CREATED");
        when(batchMapper.selectById(5001L)).thenReturn(created);
        when(lineMapper.selectCount(any())).thenReturn(1L);

        ExpenseFinanceBatchRequest currencyChanged = request();
        currencyChanged.setCurrencyCode("USD");
        assertServiceMessage("批次已有明细，不允许修改币种",
                () -> service.update(5001L, currencyChanged, "k"));

        ExpenseFinanceBatchRequest amountChanged = request();
        amountChanged.setTotalNetAmount(new BigDecimal("99"));
        amountChanged.setTotalGrossAmount(new BigDecimal("105"));
        assertServiceMessage("批次已有明细，请通过增删明细更新金额合计，不允许手工修改",
                () -> service.update(5001L, amountChanged, "k"));
    }

    @Test
    void update_updatesCreatedBatchWithoutLinesAndAudits() {
        ExpenseFinanceBatch created = batch(5001L, 1L, "CREATED");
        created.setDocumentCount(0);
        when(batchMapper.selectById(5001L)).thenReturn(created);
        ExpenseFinanceBatchRequest request = request();
        request.setAccountingPeriod("2026-02");
        service.update(5001L, request, "k");
        verify(batchMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(5001L), eq(StatusLog.DIM_BUSINESS),
                eq("CREATED"), eq("CREATED"), eq("UPDATE"), eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(5001L), eq(1L), eq(2L));
    }

    @Test
    void validate_fromCreatedOrValidatingMovesToReadyAndAudits() {
        for (String from : List.of("CREATED", "VALIDATING")) {
            String key = "k-" + from;
            when(idempotencyGuard.requireKey(key)).thenReturn(key);
            ExpenseFinanceBatch current = batch(5001L, 1L, from);
            ExpenseFinanceBatch locked = batch(5001L, 1L, from);
            when(batchMapper.selectById(5001L)).thenReturn(current);
            when(batchMapper.lockById(5001L)).thenReturn(locked);
            when(lineMapper.selectList(any())).thenReturn(List.of(
                    line(6001L, 5001L, 601L, 601L, "CNY", "PENDING")));
            when(billMapper.selectById(601L)).thenReturn(bill(601L, 1L, "CONFIRMED", "CNY"));
            ExpenseFinanceBatchVO vo = service.validate(1L, 5001L, null, key);
            assertEquals("READY", vo.getBatchStatus());
            assertEquals("5001", vo.getId());
            verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(5001L), eq(StatusLog.DIM_BUSINESS),
                    eq(from), eq("READY"), eq("VALIDATE"), eq(operator), anyString());
            verify(idempotencyGuard).record(eq(BIZ), eq(key), anyString(), eq(5001L), eq(1L),
                    eq(2L));
        }
    }

    @Test
    void validate_rejectsInvalidStatusAndEmptyLines() {
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "READY"));
        assertServiceMessage("当前批次状态不允许校验：READY",
                () -> service.validate(1L, 5001L, null, "k"));

        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "CREATED"));
        when(lineMapper.selectList(any())).thenReturn(List.of());
        assertServiceMessage("交接批次至少需要 1 条明细才能校验",
                () -> service.validate(1L, 5001L, null, "k"));
    }

    @Test
    void validate_rejectsLineAndBillInconsistencies() {
        ExpenseFinanceBatch current = batch(5001L, 1L, "CREATED");
        when(batchMapper.selectById(5001L)).thenReturn(current);
        when(billMapper.selectById(601L)).thenReturn(bill(601L, 1L, "CONFIRMED", "CNY"));

        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(6001L, 5001L, 601L, 601L, "CNY", "SUCCESS")));
        assertServiceMessage("仅 PENDING 明细允许校验，存在状态：SUCCESS",
                () -> service.validate(1L, 5001L, null, "k"));

        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(6001L, 5001L, 601L, 601L, "USD", "PENDING")));
        assertServiceMessage("明细币种必须与批次币种一致",
                () -> service.validate(1L, 5001L, null, "k"));

        ExpenseFinanceBatchLine blankSnapshot = line(6001L, 5001L, 601L, 601L, "CNY", "PENDING");
        blankSnapshot.setExpenseNoSnapshot("  ");
        when(lineMapper.selectList(any())).thenReturn(List.of(blankSnapshot));
        assertServiceMessage("明细费用单号快照不能为空",
                () -> service.validate(1L, 5001L, null, "k"));

        ExpenseFinanceBatchLine zeroAmount = line(6001L, 5001L, 601L, 601L, "CNY", "PENDING");
        zeroAmount.setLineAmount(BigDecimal.ZERO);
        when(lineMapper.selectList(any())).thenReturn(List.of(zeroAmount));
        assertServiceMessage("明细交接金额必须大于 0",
                () -> service.validate(1L, 5001L, null, "k"));
    }

    @Test
    void validate_rejectsBillMissingOrCrossCompanyOrWrongStatusOrCurrencyOrAmount() {
        ExpenseFinanceBatch current = batch(5001L, 1L, "CREATED");
        when(batchMapper.selectById(5001L)).thenReturn(current);
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(6001L, 5001L, 601L, 601L, "CNY", "PENDING")));

        when(billMapper.selectById(601L)).thenReturn(null);
        assertServiceMessage("费用单不存在或无权访问：601",
                () -> service.validate(1L, 5001L, null, "k"));

        when(billMapper.selectById(601L)).thenReturn(bill(601L, 2L, "CONFIRMED", "CNY"));
        assertServiceMessage("费用单不存在或无权访问：601",
                () -> service.validate(1L, 5001L, null, "k"));

        when(billMapper.selectById(601L)).thenReturn(bill(601L, 1L, "DRAFT", "CNY"));
        assertServiceMessage("费用单状态不允许交接：GAD-EXP-000001",
                () -> service.validate(1L, 5001L, null, "k"));

        when(billMapper.selectById(601L)).thenReturn(bill(601L, 1L, "CONFIRMED", "USD"));
        assertServiceMessage("费用单币种与批次币种不一致：GAD-EXP-000001",
                () -> service.validate(1L, 5001L, null, "k"));

        ExpenseBill wrongAmount = bill(601L, 1L, "CONFIRMED", "CNY");
        wrongAmount.setGrossAmount(new BigDecimal("200"));
        when(billMapper.selectById(601L)).thenReturn(wrongAmount);
        assertServiceMessage("明细交接金额与费用单含税金额不一致：GAD-EXP-000001",
                () -> service.validate(1L, 5001L, null, "k"));
    }

    @Test
    void validate_rejectsDocumentCountOrTotalsMismatch() {
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(6001L, 5001L, 601L, 601L, "CNY", "PENDING")));
        when(billMapper.selectById(601L)).thenReturn(bill(601L, 1L, "CONFIRMED", "CNY"));

        ExpenseFinanceBatch wrongCount = batch(5001L, 1L, "CREATED");
        wrongCount.setDocumentCount(2);
        when(batchMapper.selectById(5001L)).thenReturn(wrongCount);
        assertServiceMessage("交接批次单据数量与明细数量不一致，请刷新批次后重试",
                () -> service.validate(1L, 5001L, null, "k"));

        ExpenseFinanceBatch wrongTotals = batch(5001L, 1L, "CREATED");
        wrongTotals.setTotalNetAmount(new BigDecimal("99.000000"));
        wrongTotals.setTotalGrossAmount(new BigDecimal("105.000000"));
        when(batchMapper.selectById(5001L)).thenReturn(wrongTotals);
        assertServiceMessage("交接批次金额合计与明细不一致，请刷新批次后重试",
                () -> service.validate(1L, 5001L, null, "k"));
    }

    @Test
    void validate_rejectsOptimisticCasFailure() {
        ExpenseFinanceBatch current = batch(5001L, 1L, "CREATED");
        when(batchMapper.selectById(5001L)).thenReturn(current);
        when(batchMapper.lockById(5001L)).thenReturn(batch(5001L, 1L, "CREATED"));
        when(lineMapper.selectList(any())).thenReturn(List.of(
                line(6001L, 5001L, 601L, 601L, "CNY", "PENDING")));
        when(billMapper.selectById(601L)).thenReturn(bill(601L, 1L, "CONFIRMED", "CNY"));
        when(batchMapper.update(isNull(), any())).thenReturn(0);
        assertServiceMessage("财务交接批次已被他人修改或删除，请刷新后重试",
                () -> service.validate(1L, 5001L, null, "k"));
    }

    @Test
    void send_readyToSendingGeneratesExternalBatchId() {
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "READY"));
        when(batchMapper.lockById(5001L)).thenReturn(batch(5001L, 1L, "READY"));
        ExpenseFinanceBatchVO vo = service.send(1L, 5001L, null, "k");
        assertEquals("SENDING", vo.getBatchStatus());
        assertEquals("FIN-GAD-EFB000001", vo.getExternalBatchId());
        assertNotNull(vo.getSentAt());
        assertNull(vo.getErrorMessage());
        assertNull(vo.getCompletedAt());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(5001L), eq(StatusLog.DIM_BUSINESS),
                eq("READY"), eq("SENDING"), eq("SEND"), eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(5001L), eq(1L), eq(2L));
    }

    @Test
    void send_retryReusesExternalBatchIdAndSentAt() {
        LocalDateTime sentAt = LocalDateTime.of(2026, 1, 15, 10, 30, 0);
        for (String from : List.of("FAILED", "PARTIAL_FAILED")) {
            ExpenseFinanceBatch failed = batch(5001L, 1L, from);
            failed.setExternalBatchId("EXT-BATCH-1");
            failed.setSentAt(sentAt);
            failed.setCompletedAt(LocalDateTime.of(2026, 1, 15, 11, 0));
            failed.setErrorMessage("失败");
            when(batchMapper.selectById(5001L)).thenReturn(failed);
            when(batchMapper.lockById(5001L)).thenReturn(failed);
            ExpenseFinanceBatchVO vo = service.send(1L, 5001L, null, "k");
            assertEquals("SENDING", vo.getBatchStatus());
            assertEquals("EXT-BATCH-1", vo.getExternalBatchId());
            assertEquals("2026-01-15 10:30:00", vo.getSentAt());
            assertNull(vo.getCompletedAt());
            assertNull(vo.getErrorMessage());
            verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(5001L), eq(StatusLog.DIM_BUSINESS),
                    eq(from), eq("SENDING"), eq("RETRY"), eq(operator), anyString());
        }
    }

    @Test
    void send_rejectsNonSendableStatus() {
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "CREATED"));
        assertServiceMessage("当前批次状态不允许发送：CREATED",
                () -> service.send(1L, 5001L, null, "k"));
    }

    @Test
    void markResult_writesSuccessAndClearsErrorMessage() {
        ExpenseFinanceBatch sending = batch(5001L, 1L, "SENDING");
        sending.setExternalBatchId("EXT-BATCH-1");
        sending.setSentAt(LocalDateTime.of(2026, 1, 15, 10, 0));
        when(batchMapper.selectById(5001L)).thenReturn(sending);
        when(batchMapper.lockById(5001L)).thenReturn(sending);
        ExpenseFinanceBatchResultRequest request = new ExpenseFinanceBatchResultRequest();
        request.setBatchStatus("success");
        request.setExternalBatchId("EXT-BATCH-1");
        request.setExternalResult("{\"code\":0,\"ok\":true}");
        request.setErrorMessage("忽略");
        request.setCompletedAt("2026-01-15 10:05:00");
        ExpenseFinanceBatchVO vo = service.markResult(1L, 5001L, request, "k");
        assertEquals("SUCCESS", vo.getBatchStatus());
        assertEquals("EXT-BATCH-1", vo.getExternalBatchId());
        assertEquals("{\"code\":0,\"ok\":true}", vo.getExternalResult());
        assertNull(vo.getErrorMessage());
        assertEquals("2026-01-15 10:05:00", vo.getCompletedAt());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(5001L), eq(StatusLog.DIM_BUSINESS),
                eq("SENDING"), eq("SUCCESS"), eq("RESULT"), eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(5001L), eq(1L), eq(2L));
    }

    @Test
    void markResult_writesFailedAndPartialFailedWithErrorMessage() {
        for (String target : List.of("FAILED", "PARTIAL_FAILED")) {
            ExpenseFinanceBatch sending = batch(5001L, 1L, "SENDING");
            sending.setExternalBatchId("EXT-BATCH-1");
            sending.setSentAt(LocalDateTime.of(2026, 1, 15, 10, 0));
            when(batchMapper.selectById(5001L)).thenReturn(sending);
            when(batchMapper.lockById(5001L)).thenReturn(sending);
            ExpenseFinanceBatchResultRequest request = new ExpenseFinanceBatchResultRequest();
            request.setBatchStatus(target);
            request.setErrorMessage("财务接口处理失败");
            ExpenseFinanceBatchVO vo = service.markResult(1L, 5001L, request, "k");
            assertEquals(target, vo.getBatchStatus());
            assertEquals("EXT-BATCH-1", vo.getExternalBatchId());
            assertEquals("财务接口处理失败", vo.getErrorMessage());
            assertNotNull(vo.getCompletedAt());
            verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(5001L), eq(StatusLog.DIM_BUSINESS),
                    eq("SENDING"), eq(target), eq("RESULT"), eq(operator), anyString());
        }
    }

    @Test
    void markResult_rejectsMissingErrorMessageAndInvalidStatus() {
        ExpenseFinanceBatchResultRequest failed = new ExpenseFinanceBatchResultRequest();
        failed.setBatchStatus("FAILED");
        failed.setErrorMessage("  ");
        assertServiceMessage("错误信息不能为空",
                () -> service.markResult(1L, 5001L, failed, "k"));

        ExpenseFinanceBatchResultRequest invalid = new ExpenseFinanceBatchResultRequest();
        invalid.setBatchStatus("CANCELLED");
        assertServiceMessage("批次结果状态不正确：CANCELLED",
                () -> service.markResult(1L, 5001L, invalid, "k"));
    }

    @Test
    void markResult_rejectsNonSendingBatch() {
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "READY"));
        ExpenseFinanceBatchResultRequest request = new ExpenseFinanceBatchResultRequest();
        request.setBatchStatus("SUCCESS");
        assertServiceMessage("仅 SENDING 状态批次允许回写结果：READY",
                () -> service.markResult(1L, 5001L, request, "k"));
    }

    @Test
    void markResult_rejectsExternalBatchIdMismatch() {
        ExpenseFinanceBatch sending = batch(5001L, 1L, "SENDING");
        sending.setExternalBatchId("EXT-BATCH-1");
        when(batchMapper.selectById(5001L)).thenReturn(sending);
        ExpenseFinanceBatchResultRequest request = new ExpenseFinanceBatchResultRequest();
        request.setBatchStatus("SUCCESS");
        request.setExternalBatchId("EXT-BATCH-2");
        assertServiceMessage("外部批次ID与已发送批次不一致，重试必须复用原外部批次ID",
                () -> service.markResult(1L, 5001L, request, "k"));
    }

    @Test
    void markResult_rejectsCompletedAtBeforeSentAt() {
        ExpenseFinanceBatch sending = batch(5001L, 1L, "SENDING");
        sending.setExternalBatchId("EXT-BATCH-1");
        sending.setSentAt(LocalDateTime.of(2026, 1, 15, 10, 0));
        when(batchMapper.selectById(5001L)).thenReturn(sending);
        ExpenseFinanceBatchResultRequest request = new ExpenseFinanceBatchResultRequest();
        request.setBatchStatus("SUCCESS");
        request.setCompletedAt("2026-01-15 09:59:59");
        assertServiceMessage("完成时间不能早于发送时间",
                () -> service.markResult(1L, 5001L, request, "k"));
    }

    @Test
    void markResult_rejectsInvalidJsonAndInvalidDateTime() {
        ExpenseFinanceBatchResultRequest badJson = new ExpenseFinanceBatchResultRequest();
        badJson.setBatchStatus("SUCCESS");
        badJson.setExternalResult("{bad");
        assertServiceMessage("财务接口返回摘要必须是合法的 JSON",
                () -> service.markResult(1L, 5001L, badJson, "k"));

        ExpenseFinanceBatchResultRequest badTime = new ExpenseFinanceBatchResultRequest();
        badTime.setBatchStatus("SUCCESS");
        badTime.setCompletedAt("2026/01/15");
        assertServiceMessage("完成时间格式不正确，应为 yyyy-MM-dd HH:mm:ss",
                () -> service.markResult(1L, 5001L, badTime, "k"));
    }

    @Test
    void cancel_allowedFromMutableStatuses() {
        for (String from : List.of("CREATED", "VALIDATING", "READY")) {
            ExpenseFinanceBatch batch = batch(5001L, 1L, from);
            when(batchMapper.selectById(5001L)).thenReturn(batch);
            when(batchMapper.lockById(5001L)).thenReturn(batch);
            ExpenseFinanceBatchVO vo = service.cancel(1L, 5001L, null, "k");
            assertEquals("CANCELLED", vo.getBatchStatus());
            verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(5001L), eq(StatusLog.DIM_BUSINESS),
                    eq(from), eq("CANCELLED"), eq("CANCEL"), eq(operator), anyString());
        }
    }

    @Test
    void cancel_rejectsNonMutableAndTerminalStatuses() {
        for (String from : List.of("SENDING", "SUCCESS", "PARTIAL_FAILED", "FAILED",
                "CANCELLED")) {
            when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, from));
            assertServiceMessage("当前批次状态不允许取消：" + from,
                    () -> service.cancel(1L, 5001L, null, "k"));
        }
    }

    @Test
    void detail_andPage_areCompanyIsolated() {
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 2L, "CREATED"));
        assertServiceMessage("交接批次不存在", () -> service.detail(1L, 5001L));

        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "CREATED"));
        ExpenseFinanceBatchVO vo = service.detail(1L, 5001L);
        assertEquals("5001", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-EFB000001", vo.getBatchNo());
        assertEquals("2026-01-31", vo.getBatchDate());

        ExpenseFinanceBatchQuery badRange = new ExpenseFinanceBatchQuery();
        badRange.setCompanyId(1L);
        badRange.setBatchDateFrom(LocalDate.of(2026, 2, 1));
        badRange.setBatchDateTo(LocalDate.of(2026, 1, 1));
        assertServiceMessage("交接日期起始不能晚于结束日期", () -> service.page(badRange));

        ExpenseFinanceBatchQuery badStatus = new ExpenseFinanceBatchQuery();
        badStatus.setCompanyId(1L);
        badStatus.setBatchStatus("UNKNOWN");
        assertServiceMessage("批次状态不正确：UNKNOWN", () -> service.page(badStatus));

        Page<ExpenseFinanceBatch> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(batch(5001L, 1L, "READY")));
        when(batchMapper.selectPage(any(), any())).thenReturn(page);
        ExpenseFinanceBatchQuery query = new ExpenseFinanceBatchQuery();
        query.setCompanyId(1L);
        query.setKeyword("GAD");
        query.setBatchStatus("ready");
        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        assertEquals("READY", result.getRecords().get(0).getBatchStatus());
    }

    @Test
    void idempotentReplay_validateReturnsStoredBatchWithoutUpdates() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(5001L);
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "READY"));
        ExpenseFinanceBatchVO vo = service.validate(1L, 5001L, null, "k");
        assertEquals("READY", vo.getBatchStatus());
        verify(batchMapper, never()).lockById(any());
        verify(batchMapper, never()).update(isNull(), any());
    }

    @Test
    void stateMachine_batchMatrix() {
        assertTrue(ExpenseFinanceConstants.canBatchTransit("CREATED", "VALIDATING"));
        assertTrue(ExpenseFinanceConstants.canBatchTransit("CREATED", "CANCELLED"));
        assertTrue(ExpenseFinanceConstants.canBatchTransit("VALIDATING", "READY"));
        assertTrue(ExpenseFinanceConstants.canBatchTransit("READY", "SENDING"));
        assertTrue(ExpenseFinanceConstants.canBatchTransit("READY", "CANCELLED"));
        assertTrue(ExpenseFinanceConstants.canBatchTransit("SENDING", "SUCCESS"));
        assertTrue(ExpenseFinanceConstants.canBatchTransit("SENDING", "PARTIAL_FAILED"));
        assertTrue(ExpenseFinanceConstants.canBatchTransit("SENDING", "FAILED"));
        assertTrue(ExpenseFinanceConstants.canBatchTransit("FAILED", "SENDING"));
        assertTrue(ExpenseFinanceConstants.canBatchTransit("PARTIAL_FAILED", "SENDING"));
        assertTrue(!ExpenseFinanceConstants.canBatchTransit("SUCCESS", "SENDING"));
        assertTrue(!ExpenseFinanceConstants.canBatchTransit("CANCELLED", "SENDING"));
        assertTrue(!ExpenseFinanceConstants.canBatchTransit("SENDING", "CANCELLED"));
        assertTrue(!ExpenseFinanceConstants.canBatchTransit(null, "READY"));
        assertTrue(ExpenseFinanceConstants.isBatchLineMutable("CREATED"));
        assertTrue(ExpenseFinanceConstants.isBatchLineMutable("VALIDATING"));
        assertTrue(ExpenseFinanceConstants.isBatchLineMutable("READY"));
        assertTrue(!ExpenseFinanceConstants.isBatchLineMutable("SENDING"));
        assertTrue(!ExpenseFinanceConstants.isBatchLineMutable("CANCELLED"));
        assertTrue(ExpenseFinanceConstants.isBatchTerminal("SUCCESS"));
        assertTrue(ExpenseFinanceConstants.isBatchTerminal("CANCELLED"));
        assertTrue(!ExpenseFinanceConstants.isBatchTerminal("FAILED"));
    }
}
