package com.bory.gad.expense.finance;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.expense.bill.domain.ExpenseBill;
import com.bory.gad.expense.bill.mapper.ExpenseBillMapper;
import com.bory.gad.expense.finance.constants.ExpenseFinanceConstants;
import com.bory.gad.expense.finance.domain.ExpenseFinanceBatch;
import com.bory.gad.expense.finance.domain.ExpenseFinanceBatchLine;
import com.bory.gad.expense.finance.dto.ExpenseFinanceBatchLineQuery;
import com.bory.gad.expense.finance.dto.ExpenseFinanceBatchLineRequest;
import com.bory.gad.expense.finance.dto.ExpenseFinanceBatchLineResultRequest;
import com.bory.gad.expense.finance.mapper.ExpenseFinanceBatchLineMapper;
import com.bory.gad.expense.finance.mapper.ExpenseFinanceBatchMapper;
import com.bory.gad.expense.finance.service.impl.ExpenseFinanceBatchLineServiceImpl;
import com.bory.gad.expense.finance.service.impl.ExpenseFinanceBatchLineTxService;
import com.bory.gad.expense.finance.vo.ExpenseFinanceBatchLineVO;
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
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 财务交接批次明细守卫（GAD-10 批次8C）：
 * 仅 CREATED/VALIDATING/READY 批次可增删明细；费用单须同公司且 CONFIRMED/POSTED/CLOSED、币种与批次一致、
 * 交接金额等于费用单含税金额、快照须与费用单号一致；(batch_id, expense_id) 唯一且不得存在于其他未作废/未失败批次；
 * 仅 PENDING 明细可移除，移除/新增后同步重算批次汇总；结果回写仅 SENDING 批次、按明细状态机流转，
 * SUCCESS 必填财务系统单据号、FAILED/REJECTED 必填错误说明、PENDING 清空结果；
 * 无 PENDING 时自动同步批次 SUCCESS/PARTIAL_FAILED/FAILED；公司隔离、幂等回放、审计与 CAS 守卫。
 */
class ExpenseFinanceBatchLineGuardTest extends ExpenseFinanceGuardTestBase {

    private static final String BIZ_LINE = ExpenseFinanceConstants.BIZ_FINANCE_BATCH_LINE;
    private static final String BIZ_BATCH = ExpenseFinanceConstants.BIZ_FINANCE_BATCH;

    private ExpenseFinanceBatchLineMapper lineMapper;
    private ExpenseFinanceBatchMapper batchMapper;
    private ExpenseBillMapper billMapper;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private ExpenseFinanceBatchLineServiceImpl service;

    @BeforeEach
    void setUp() {
        lineMapper = mock(ExpenseFinanceBatchLineMapper.class);
        batchMapper = mock(ExpenseFinanceBatchMapper.class);
        billMapper = mock(ExpenseBillMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        ExpenseFinanceBatchLineTxService realTx = new ExpenseFinanceBatchLineTxService(lineMapper,
                batchMapper, billMapper, auditTrail, idempotencyGuard);
        service = new ExpenseFinanceBatchLineServiceImpl(realTx, lineMapper, batchMapper,
                billMapper, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(lineMapper.insert(any(ExpenseFinanceBatchLine.class))).thenAnswer(invocation -> {
            ExpenseFinanceBatchLine entity = invocation.getArgument(0);
            entity.setId(6001L);
            return 1;
        });
        when(lineMapper.update(isNull(), any())).thenReturn(1);
        when(lineMapper.delete(any())).thenReturn(1);
        when(batchMapper.update(isNull(), any())).thenReturn(1);
        when(lineMapper.selectCount(any())).thenReturn(0L);
        when(lineMapper.selectList(any())).thenReturn(List.of());
        when(lineMapper.countByExpenseInActiveBatches(anyLong(), anyLong())).thenReturn(0L);
    }

    private static ExpenseFinanceBatch batch(long id, long companyId, String status) {
        ExpenseFinanceBatch batch = new ExpenseFinanceBatch();
        batch.setId(id);
        batch.setCompanyId(companyId);
        batch.setBatchNo("GAD-EFB000001");
        batch.setBatchDate(LocalDate.of(2026, 1, 31));
        batch.setAccountingPeriod("2026-01");
        batch.setCurrencyCode("CNY");
        batch.setDocumentCount(0);
        batch.setTotalNetAmount(new BigDecimal("0.000000"));
        batch.setTotalTaxAmount(new BigDecimal("0.000000"));
        batch.setTotalGrossAmount(new BigDecimal("0.000000"));
        batch.setBatchStatus(status);
        batch.setCreatedBy(2L);
        batch.setSentAt(LocalDateTime.of(2026, 1, 31, 10, 0));
        return batch;
    }

    private static ExpenseFinanceBatchLine line(long id, long batchId, long expenseId,
                                                String amount, String currency, String status) {
        ExpenseFinanceBatchLine line = new ExpenseFinanceBatchLine();
        line.setId(id);
        line.setBatchId(batchId);
        line.setExpenseId(expenseId);
        line.setExpenseNoSnapshot("GAD-EXP-000001");
        line.setLineAmount(new BigDecimal(amount));
        line.setCurrencyCode(currency);
        line.setLineStatus(status);
        return line;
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

    private static ExpenseFinanceBatchLineRequest addRequest() {
        ExpenseFinanceBatchLineRequest request = new ExpenseFinanceBatchLineRequest();
        request.setCompanyId(1L);
        request.setBatchId(5001L);
        request.setExpenseId(601L);
        request.setLineAmount(new BigDecimal("106"));
        request.setCurrencyCode("cny");
        return request;
    }

    private static ExpenseFinanceBatchLineResultRequest resultRequest(String target) {
        ExpenseFinanceBatchLineResultRequest request = new ExpenseFinanceBatchLineResultRequest();
        request.setLineStatus(target);
        return request;
    }

    private static void assertServiceMessage(String expected, org.junit.jupiter.api.function.Executable call) {
        ServiceException ex = assertThrows(ServiceException.class, call);
        assertTrue(ex.getMessage().contains(expected), "实际消息：" + ex.getMessage());
    }

    @Test
    void add_insertsPendingLineRefreshesBatchTotalsAndAudits() {
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "CREATED"));
        when(batchMapper.lockById(5001L)).thenReturn(batch(5001L, 1L, "CREATED"));
        when(billMapper.selectById(601L)).thenReturn(bill(601L, 1L, "CONFIRMED", "CNY"));
        String id = service.add(addRequest(), "k");
        assertEquals("6001", id);
        ArgumentCaptor<ExpenseFinanceBatchLine> captor =
                ArgumentCaptor.forClass(ExpenseFinanceBatchLine.class);
        verify(lineMapper).insert(captor.capture());
        ExpenseFinanceBatchLine saved = captor.getValue();
        assertEquals("PENDING", saved.getLineStatus());
        assertEquals("GAD-EXP-000001", saved.getExpenseNoSnapshot());
        assertEquals("CNY", saved.getCurrencyCode());
        assertEquals(0, new BigDecimal("106").compareTo(saved.getLineAmount()));
        assertNotNull(saved.getCreatedAt());
        assertNull(saved.getExternalDocumentNo());
        verify(batchMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ_LINE), eq(6001L), eq(StatusLog.DIM_BUSINESS),
                isNull(), eq("PENDING"), eq("ADD"), eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ_LINE), eq("k"), anyString(), eq(6001L), eq(1L),
                eq(2L));
    }

    @Test
    void add_replaysIdempotentAndTranslatesDuplicateKey() {
        when(idempotencyGuard.findReplayResult(eq(BIZ_LINE), eq("k"), anyString()))
                .thenReturn(6001L);
        assertEquals("6001", service.add(addRequest(), "k"));
        verify(lineMapper, never()).insert(any(ExpenseFinanceBatchLine.class));

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "CREATED"));
        when(billMapper.selectById(601L)).thenReturn(bill(601L, 1L, "CONFIRMED", "CNY"));
        when(batchMapper.lockById(5001L)).thenReturn(batch(5001L, 1L, "CREATED"));
        when(lineMapper.insert(any(ExpenseFinanceBatchLine.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        assertServiceMessage("该费用单已在本批次明细中", () -> service.add(addRequest(), "k"));
    }

    @Test
    void add_rejectsNonMutableBatch() {
        for (String status : List.of("SENDING", "SUCCESS", "PARTIAL_FAILED", "FAILED",
                "CANCELLED")) {
            when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, status));
            assertServiceMessage("仅 CREATED/VALIDATING/READY 状态的批次允许维护明细",
                    () -> service.add(addRequest(), "k"));
        }
    }

    @Test
    void add_rejectsMissingIdsAndNonPositiveAmount() {
        ExpenseFinanceBatchLineRequest noBatch = addRequest();
        noBatch.setBatchId(null);
        assertServiceMessage("交接批次ID不能为空", () -> service.add(noBatch, "k"));

        ExpenseFinanceBatchLineRequest noExpense = addRequest();
        noExpense.setExpenseId(0L);
        assertServiceMessage("费用单ID不能为空", () -> service.add(noExpense, "k"));

        ExpenseFinanceBatchLineRequest zeroAmount = addRequest();
        zeroAmount.setLineAmount(BigDecimal.ZERO);
        assertServiceMessage("交接金额必须大于 0", () -> service.add(zeroAmount, "k"));

        ExpenseFinanceBatchLineRequest excessScale = addRequest();
        excessScale.setLineAmount(new BigDecimal("106.1234567"));
        assertServiceMessage("交接金额小数位超长，最多 6 位",
                () -> service.add(excessScale, "k"));
    }

    @Test
    void add_rejectsBillMissingOrCrossCompany() {
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "CREATED"));
        when(billMapper.selectById(601L)).thenReturn(null);
        assertServiceMessage("费用单不存在或无权访问", () -> service.add(addRequest(), "k"));

        when(billMapper.selectById(601L)).thenReturn(bill(601L, 2L, "CONFIRMED", "CNY"));
        assertServiceMessage("费用单不存在或无权访问", () -> service.add(addRequest(), "k"));
    }

    @Test
    void add_rejectsBillWrongStatusAndCurrencyMismatch() {
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "CREATED"));
        when(billMapper.selectById(601L)).thenReturn(bill(601L, 1L, "DRAFT", "CNY"));
        assertServiceMessage("费用单状态不允许交接：GAD-EXP-000001",
                () -> service.add(addRequest(), "k"));

        when(billMapper.selectById(601L)).thenReturn(bill(601L, 1L, "CONFIRMED", "CNY"));
        ExpenseFinanceBatchLineRequest wrongCurrency = addRequest();
        wrongCurrency.setCurrencyCode("USD");
        assertServiceMessage("明细币种必须与交接批次币种一致",
                () -> service.add(wrongCurrency, "k"));

        when(billMapper.selectById(601L)).thenReturn(bill(601L, 1L, "CONFIRMED", "USD"));
        assertServiceMessage("费用单币种与交接批次币种不一致",
                () -> service.add(addRequest(), "k"));
    }

    @Test
    void add_rejectsAmountMismatchAndSnapshotMismatchAndBlankBillNo() {
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "CREATED"));
        when(billMapper.selectById(601L)).thenReturn(bill(601L, 1L, "CONFIRMED", "CNY"));

        ExpenseFinanceBatchLineRequest wrongAmount = addRequest();
        wrongAmount.setLineAmount(new BigDecimal("100"));
        assertServiceMessage("交接金额必须等于费用单含税金额",
                () -> service.add(wrongAmount, "k"));

        ExpenseFinanceBatchLineRequest wrongSnapshot = addRequest();
        wrongSnapshot.setExpenseNoSnapshot("OTHER-NO");
        assertServiceMessage("费用单号快照与费用单不一致",
                () -> service.add(wrongSnapshot, "k"));

        ExpenseBill blankNo = bill(601L, 1L, "CONFIRMED", "CNY");
        blankNo.setExpenseNo("  ");
        when(billMapper.selectById(601L)).thenReturn(blankNo);
        assertServiceMessage("费用单号快照不能为空", () -> service.add(addRequest(), "k"));
    }

    @Test
    void add_rejectsDuplicateInBatchAndActiveOtherBatch() {
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "CREATED"));
        when(billMapper.selectById(601L)).thenReturn(bill(601L, 1L, "CONFIRMED", "CNY"));
        when(lineMapper.selectCount(any())).thenReturn(1L);
        assertServiceMessage("该费用单已在本批次明细中", () -> service.add(addRequest(), "k"));

        when(lineMapper.selectCount(any())).thenReturn(0L);
        when(lineMapper.countByExpenseInActiveBatches(1L, 601L)).thenReturn(1L);
        assertServiceMessage("该费用单已存在未作废/未失败的交接批次，不能重复交接",
                () -> service.add(addRequest(), "k"));
    }

    @Test
    void add_allowsBillAlreadyInCancelledOrFailedBatchAndSnapshotMatches() {
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "READY"));
        when(batchMapper.lockById(5001L)).thenReturn(batch(5001L, 1L, "READY"));
        when(billMapper.selectById(601L)).thenReturn(bill(601L, 1L, "POSTED", "CNY"));
        when(lineMapper.countByExpenseInActiveBatches(1L, 601L)).thenReturn(0L);
        ExpenseFinanceBatchLineRequest request = addRequest();
        request.setExpenseNoSnapshot(" GAD-EXP-000001 ");
        assertEquals("6001", service.add(request, "k"));
    }

    @Test
    void add_rejectsWhenLockedBatchMissing() {
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "CREATED"));
        when(billMapper.selectById(601L)).thenReturn(bill(601L, 1L, "CONFIRMED", "CNY"));
        when(batchMapper.lockById(5001L)).thenReturn(null);
        assertServiceMessage("交接批次不存在", () -> service.add(addRequest(), "k"));
    }

    @Test
    void remove_pendingLineDeletesAndRefreshesTotals() {
        ExpenseFinanceBatchLine target = line(6001L, 5001L, 601L, "106", "CNY", "PENDING");
        ExpenseFinanceBatchLine remain = line(6002L, 5001L, 602L, "53", "CNY", "PENDING");
        when(lineMapper.selectById(6001L)).thenReturn(target);
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "CREATED"));
        when(batchMapper.lockById(5001L)).thenReturn(batch(5001L, 1L, "CREATED"));
        when(lineMapper.selectList(any())).thenReturn(List.of(target, remain));
        when(billMapper.selectById(602L)).thenReturn(bill(602L, 1L, "CLOSED", "CNY"));
        service.remove(1L, 6001L, null, "k");
        verify(lineMapper).delete(any());
        verify(batchMapper).update(isNull(), any());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ_LINE), eq(6001L), eq(StatusLog.DIM_BUSINESS),
                eq("PENDING"), isNull(), eq("REMOVE"), eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ_LINE), eq("k"), anyString(), eq(6001L), eq(1L),
                eq(2L));
    }

    @Test
    void remove_rejectsNonPendingLineAndNonMutableBatch() {
        ExpenseFinanceBatchLine success = line(6001L, 5001L, 601L, "106", "CNY", "SUCCESS");
        when(lineMapper.selectById(6001L)).thenReturn(success);
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "READY"));
        assertServiceMessage("仅 PENDING 状态的明细允许移除：SUCCESS",
                () -> service.remove(1L, 6001L, null, "k"));

        ExpenseFinanceBatchLine pending = line(6001L, 5001L, 601L, "106", "CNY", "PENDING");
        when(lineMapper.selectById(6001L)).thenReturn(pending);
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "SENDING"));
        assertServiceMessage("仅 CREATED/VALIDATING/READY 状态的批次允许维护明细",
                () -> service.remove(1L, 6001L, null, "k"));
        verify(lineMapper, never()).delete(any());
    }

    @Test
    void remove_isolatesCompanyAndReportsMissingLine() {
        ExpenseFinanceBatchLine target = line(6001L, 5001L, 601L, "106", "CNY", "PENDING");
        when(lineMapper.selectById(6001L)).thenReturn(target);
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 2L, "CREATED"));
        assertServiceMessage("交接明细不存在", () -> service.remove(1L, 6001L, null, "k"));

        when(lineMapper.selectById(6001L)).thenReturn(null);
        assertServiceMessage("交接明细不存在", () -> service.remove(1L, 6001L, null, "k"));
    }

    @Test
    void remove_rejectsCasFailure() {
        ExpenseFinanceBatchLine target = line(6001L, 5001L, 601L, "106", "CNY", "PENDING");
        when(lineMapper.selectById(6001L)).thenReturn(target);
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "CREATED"));
        when(batchMapper.lockById(5001L)).thenReturn(batch(5001L, 1L, "CREATED"));
        when(lineMapper.selectList(any())).thenReturn(List.of());
        when(lineMapper.delete(any())).thenReturn(0);
        assertServiceMessage("交接明细已被他人修改或删除，请刷新后重试",
                () -> service.remove(1L, 6001L, null, "k"));
    }

    @Test
    void markResult_pendingToSuccessSyncsSingleLineBatchToSuccess() {
        ExpenseFinanceBatchLine pending = line(6001L, 5001L, 601L, "106", "CNY", "PENDING");
        when(lineMapper.selectById(6001L)).thenReturn(pending);
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "SENDING"));
        when(batchMapper.lockById(5001L)).thenReturn(batch(5001L, 1L, "SENDING"));
        when(lineMapper.lockById(6001L)).thenReturn(pending);
        ExpenseFinanceBatchLineResultRequest request = resultRequest("success");
        request.setExternalDocumentNo("FIN-DOC-1");
        request.setErrorCode("E1");
        request.setErrorMessage("忽略");
        ExpenseFinanceBatchLineVO vo = service.markResult(1L, 6001L, request, "k");
        assertEquals("SUCCESS", vo.getLineStatus());
        assertEquals("FIN-DOC-1", vo.getExternalDocumentNo());
        assertNull(vo.getErrorCode());
        assertNull(vo.getErrorMessage());
        assertNotNull(vo.getProcessedAt());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ_LINE), eq(6001L), eq(StatusLog.DIM_BUSINESS),
                eq("PENDING"), eq("SUCCESS"), eq("RESULT"), eq(operator), anyString());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ_BATCH), eq(5001L), eq(StatusLog.DIM_BUSINESS),
                eq("SENDING"), eq("SUCCESS"), eq("RESULT"), eq(operator), anyString());
        verify(batchMapper).update(isNull(), any());
        verify(idempotencyGuard).record(eq(BIZ_LINE), eq("k"), anyString(), eq(6001L), eq(1L),
                eq(2L));
    }

    @Test
    void markResult_rejectsMissingExternalDocumentNoAndErrorMessages() {
        ExpenseFinanceBatchLineResultRequest success = resultRequest("SUCCESS");
        assertServiceMessage("SUCCESS 状态必须填写财务系统单据号",
                () -> service.markResult(1L, 6001L, success, "k"));

        for (String target : List.of("FAILED", "REJECTED")) {
            ExpenseFinanceBatchLineResultRequest failed = resultRequest(target);
            assertServiceMessage("FAILED/REJECTED 状态必须填写错误说明",
                    () -> service.markResult(1L, 6001L, failed, "k"));
        }
    }

    @Test
    void markResult_invalidTargetAndInvalidProcessedAtAndInvalidCompany() {
        ExpenseFinanceBatchLineResultRequest invalid = resultRequest("DONE");
        assertServiceMessage("明细结果状态不正确：DONE",
                () -> service.markResult(1L, 6001L, invalid, "k"));

        ExpenseFinanceBatchLineResultRequest badTime = resultRequest("FAILED");
        badTime.setErrorMessage("失败");
        badTime.setProcessedAt("2026/01/01");
        assertServiceMessage("处理时间格式不正确，应为 yyyy-MM-dd HH:mm:ss",
                () -> service.markResult(1L, 6001L, badTime, "k"));

        ExpenseFinanceBatchLine pending = line(6001L, 5001L, 601L, "106", "CNY", "PENDING");
        when(lineMapper.selectById(6001L)).thenReturn(pending);
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 2L, "SENDING"));
        ExpenseFinanceBatchLineResultRequest success = resultRequest("SUCCESS");
        success.setExternalDocumentNo("FIN-DOC-1");
        assertServiceMessage("交接明细不存在",
                () -> service.markResult(1L, 6001L, success, "k"));
    }

    @Test
    void markResult_rejectsBatchNotSending() {
        ExpenseFinanceBatchLine pending = line(6001L, 5001L, 601L, "106", "CNY", "PENDING");
        when(lineMapper.selectById(6001L)).thenReturn(pending);
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "READY"));
        ExpenseFinanceBatchLineResultRequest request = resultRequest("SUCCESS");
        request.setExternalDocumentNo("FIN-DOC-1");
        assertServiceMessage("仅 SENDING 状态批次允许回写明细结果",
                () -> service.markResult(1L, 6001L, request, "k"));
    }

    @Test
    void markResult_rejectsTerminalLineTransitions() {
        ExpenseFinanceBatchLine successLine = line(6001L, 5001L, 601L, "106", "CNY", "SUCCESS");
        when(lineMapper.selectById(6001L)).thenReturn(successLine);
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "SENDING"));
        ExpenseFinanceBatchLineResultRequest fail = resultRequest("FAILED");
        fail.setErrorMessage("失败");
        assertServiceMessage("明细状态不允许从 SUCCESS 流转到 FAILED",
                () -> service.markResult(1L, 6001L, fail, "k"));

        ExpenseFinanceBatchLine rejectedLine = line(6001L, 5001L, 601L, "106", "CNY", "REJECTED");
        when(lineMapper.selectById(6001L)).thenReturn(rejectedLine);
        ExpenseFinanceBatchLineResultRequest succeed = resultRequest("SUCCESS");
        succeed.setExternalDocumentNo("FIN-DOC-1");
        assertServiceMessage("明细状态不允许从 REJECTED 流转到 SUCCESS",
                () -> service.markResult(1L, 6001L, succeed, "k"));
    }

    @Test
    void markResult_failedToPendingRetryClearsResultWithoutBatchSync() {
        ExpenseFinanceBatchLine failed = line(6001L, 5001L, 601L, "106", "CNY", "FAILED");
        failed.setErrorMessage("上次失败");
        when(lineMapper.selectById(6001L)).thenReturn(failed);
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "SENDING"));
        when(batchMapper.lockById(5001L)).thenReturn(batch(5001L, 1L, "SENDING"));
        when(lineMapper.lockById(6001L)).thenReturn(failed);
        when(lineMapper.selectList(any())).thenReturn(List.of(failed));
        ExpenseFinanceBatchLineVO vo = service.markResult(1L, 6001L, resultRequest("pending"), "k");
        assertEquals("PENDING", vo.getLineStatus());
        assertNull(vo.getExternalDocumentNo());
        assertNull(vo.getErrorMessage());
        assertNull(vo.getProcessedAt());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ_LINE), eq(6001L), eq(StatusLog.DIM_BUSINESS),
                eq("FAILED"), eq("PENDING"), eq("RESULT"), eq(operator), anyString());
        verify(batchMapper, never()).update(isNull(), any());
    }

    @Test
    void markResult_failedToSuccessSyncsBatchSuccess() {
        ExpenseFinanceBatchLine failed = line(6001L, 5001L, 601L, "106", "CNY", "FAILED");
        when(lineMapper.selectById(6001L)).thenReturn(failed);
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "SENDING"));
        when(batchMapper.lockById(5001L)).thenReturn(batch(5001L, 1L, "SENDING"));
        when(lineMapper.lockById(6001L)).thenReturn(failed);
        ExpenseFinanceBatchLineResultRequest request = resultRequest("SUCCESS");
        request.setExternalDocumentNo("FIN-DOC-2");
        request.setProcessedAt("2026-01-31 11:00:00");
        ExpenseFinanceBatchLineVO vo = service.markResult(1L, 6001L, request, "k");
        assertEquals("SUCCESS", vo.getLineStatus());
        assertEquals("2026-01-31 11:00:00", vo.getProcessedAt());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ_BATCH), eq(5001L), eq(StatusLog.DIM_BUSINESS),
                eq("SENDING"), eq("SUCCESS"), eq("RESULT"), eq(operator), anyString());
    }

    @Test
    void markResult_mixedResultSyncsBatchPartialFailed() {
        ExpenseFinanceBatchLine pending = line(6001L, 5001L, 601L, "106", "CNY", "PENDING");
        ExpenseFinanceBatchLine otherFailed = line(6002L, 5001L, 602L, "53", "CNY", "FAILED");
        when(lineMapper.selectById(6001L)).thenReturn(pending);
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "SENDING"));
        when(batchMapper.lockById(5001L)).thenReturn(batch(5001L, 1L, "SENDING"));
        when(lineMapper.lockById(6001L)).thenReturn(pending);
        when(lineMapper.selectList(any())).thenReturn(List.of(pending, otherFailed));
        ExpenseFinanceBatchLineResultRequest request = resultRequest("SUCCESS");
        request.setExternalDocumentNo("FIN-DOC-1");
        service.markResult(1L, 6001L, request, "k");
        verify(auditTrail).logStatus(eq(1L), eq(BIZ_BATCH), eq(5001L), eq(StatusLog.DIM_BUSINESS),
                eq("SENDING"), eq("PARTIAL_FAILED"), eq("RESULT"), eq(operator), anyString());
        verify(batchMapper).update(isNull(), any());
    }

    @Test
    void markResult_allFailedSyncsBatchFailed() {
        ExpenseFinanceBatchLine pending = line(6001L, 5001L, 601L, "106", "CNY", "PENDING");
        when(lineMapper.selectById(6001L)).thenReturn(pending);
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "SENDING"));
        when(batchMapper.lockById(5001L)).thenReturn(batch(5001L, 1L, "SENDING"));
        when(lineMapper.lockById(6001L)).thenReturn(pending);
        ExpenseFinanceBatchLineResultRequest request = resultRequest("FAILED");
        request.setErrorCode("FIN-500");
        request.setErrorMessage("财务系统拒绝");
        ExpenseFinanceBatchLineVO vo = service.markResult(1L, 6001L, request, "k");
        assertEquals("FAILED", vo.getLineStatus());
        assertEquals("FIN-500", vo.getErrorCode());
        assertEquals("财务系统拒绝", vo.getErrorMessage());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ_BATCH), eq(5001L), eq(StatusLog.DIM_BUSINESS),
                eq("SENDING"), eq("FAILED"), eq("RESULT"), eq(operator), anyString());
    }

    @Test
    void markResult_rejectedCountsAsFailureSyncsBatchFailed() {
        ExpenseFinanceBatchLine pending = line(6001L, 5001L, 601L, "106", "CNY", "PENDING");
        when(lineMapper.selectById(6001L)).thenReturn(pending);
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "SENDING"));
        when(batchMapper.lockById(5001L)).thenReturn(batch(5001L, 1L, "SENDING"));
        when(lineMapper.lockById(6001L)).thenReturn(pending);
        ExpenseFinanceBatchLineResultRequest request = resultRequest("REJECTED");
        request.setErrorMessage("资料不全");
        service.markResult(1L, 6001L, request, "k");
        verify(auditTrail).logStatus(eq(1L), eq(BIZ_BATCH), eq(5001L), eq(StatusLog.DIM_BUSINESS),
                eq("SENDING"), eq("FAILED"), eq("RESULT"), eq(operator), anyString());
    }

    @Test
    void markResult_pendingRemainsKeepsBatchSending() {
        ExpenseFinanceBatchLine pending = line(6001L, 5001L, 601L, "106", "CNY", "PENDING");
        ExpenseFinanceBatchLine otherPending = line(6002L, 5001L, 602L, "53", "CNY", "PENDING");
        when(lineMapper.selectById(6001L)).thenReturn(pending);
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "SENDING"));
        when(batchMapper.lockById(5001L)).thenReturn(batch(5001L, 1L, "SENDING"));
        when(lineMapper.lockById(6001L)).thenReturn(pending);
        when(lineMapper.selectList(any())).thenReturn(List.of(pending, otherPending));
        ExpenseFinanceBatchLineResultRequest request = resultRequest("SUCCESS");
        request.setExternalDocumentNo("FIN-DOC-1");
        service.markResult(1L, 6001L, request, "k");
        verify(batchMapper, never()).update(isNull(), any());
        verify(auditTrail, never()).logStatus(eq(1L), eq(BIZ_BATCH), eq(5001L),
                eq(StatusLog.DIM_BUSINESS), anyString(), anyString(), anyString(), eq(operator),
                anyString());
    }

    @Test
    void markResult_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(eq(BIZ_LINE), eq("k"), anyString()))
                .thenReturn(6001L);
        ExpenseFinanceBatchLine stored = line(6001L, 5001L, 601L, "106", "CNY", "SUCCESS");
        stored.setExternalDocumentNo("FIN-DOC-1");
        when(lineMapper.selectById(6001L)).thenReturn(stored);
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "SUCCESS"));
        ExpenseFinanceBatchLineResultRequest request = resultRequest("SUCCESS");
        request.setExternalDocumentNo("FIN-DOC-1");
        ExpenseFinanceBatchLineVO vo = service.markResult(1L, 6001L, request, "k");
        assertEquals("SUCCESS", vo.getLineStatus());
        verify(lineMapper, never()).lockById(any());
    }

    @Test
    void page_andDetail_areCompanyIsolated() {
        ExpenseFinanceBatchLineQuery noBatch = new ExpenseFinanceBatchLineQuery();
        noBatch.setCompanyId(1L);
        assertServiceMessage("交接批次ID不能为空", () -> service.page(noBatch));

        ExpenseFinanceBatchLineQuery cross = new ExpenseFinanceBatchLineQuery();
        cross.setCompanyId(2L);
        cross.setBatchId(5001L);
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "CREATED"));
        assertServiceMessage("交接批次不存在", () -> service.page(cross));

        Page<ExpenseFinanceBatchLine> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(line(6001L, 5001L, 601L, "106", "CNY", "PENDING")));
        when(lineMapper.selectPage(any(), any())).thenReturn(page);
        ExpenseFinanceBatchLineQuery query = new ExpenseFinanceBatchLineQuery();
        query.setCompanyId(1L);
        query.setBatchId(5001L);
        query.setLineStatus("pending");
        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        assertEquals("PENDING", result.getRecords().get(0).getLineStatus());
        assertEquals("6001", result.getRecords().get(0).getId());

        ExpenseFinanceBatchLineQuery badStatus = new ExpenseFinanceBatchLineQuery();
        badStatus.setCompanyId(1L);
        badStatus.setBatchId(5001L);
        badStatus.setLineStatus("BAD");
        assertServiceMessage("明细状态不正确：BAD", () -> service.page(badStatus));

        when(lineMapper.selectById(6001L))
                .thenReturn(line(6001L, 5001L, 601L, "106", "CNY", "PENDING"));
        ExpenseFinanceBatchLineVO vo = service.detail(1L, 6001L);
        assertEquals("CNY", vo.getCurrencyCode());
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 2L, "CREATED"));
        assertServiceMessage("交接明细不存在", () -> service.detail(1L, 6001L));
    }

    @Test
    void stateMachine_lineMatrix() {
        assertTrue(ExpenseFinanceConstants.canLineTransit("PENDING", "SUCCESS"));
        assertTrue(ExpenseFinanceConstants.canLineTransit("PENDING", "FAILED"));
        assertTrue(ExpenseFinanceConstants.canLineTransit("PENDING", "REJECTED"));
        assertTrue(ExpenseFinanceConstants.canLineTransit("FAILED", "PENDING"));
        assertTrue(ExpenseFinanceConstants.canLineTransit("FAILED", "SUCCESS"));
        assertTrue(ExpenseFinanceConstants.canLineTransit("FAILED", "REJECTED"));
        assertTrue(!ExpenseFinanceConstants.canLineTransit("SUCCESS", "FAILED"));
        assertTrue(!ExpenseFinanceConstants.canLineTransit("REJECTED", "SUCCESS"));
        assertTrue(!ExpenseFinanceConstants.canLineTransit("PENDING", "PENDING"));
        assertTrue(ExpenseFinanceConstants.isLineTerminal("SUCCESS"));
        assertTrue(ExpenseFinanceConstants.isLineTerminal("REJECTED"));
        assertTrue(!ExpenseFinanceConstants.isLineTerminal("FAILED"));
        assertTrue(!ExpenseFinanceConstants.isLineTerminal("PENDING"));
    }
}
