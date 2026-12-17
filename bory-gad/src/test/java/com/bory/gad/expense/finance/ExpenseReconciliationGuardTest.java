package com.bory.gad.expense.finance;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.expense.finance.constants.ExpenseFinanceConstants;
import com.bory.gad.expense.finance.domain.ExpenseFinanceBatch;
import com.bory.gad.expense.finance.domain.ExpenseReconciliation;
import com.bory.gad.expense.finance.dto.ExpenseReconciliationQuery;
import com.bory.gad.expense.finance.dto.ExpenseReconciliationRequest;
import com.bory.gad.expense.finance.mapper.ExpenseFinanceBatchMapper;
import com.bory.gad.expense.finance.mapper.ExpenseReconciliationMapper;
import com.bory.gad.expense.finance.service.impl.ExpenseReconciliationServiceImpl;
import com.bory.gad.expense.finance.service.impl.ExpenseReconciliationTxService;
import com.bory.gad.expense.finance.vo.ExpenseReconciliationVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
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
 * 财务对账记录守卫（GAD-10 批次8C）：
 * 发号 GAD_EXPENSE_RECONCILIATION 拒绝手工编号；BATCH 必填同公司批次且币种一致、PERIOD 必填期间；
 * 金额可带符号 6 位小数，difference_amount = internal - external 服务端计算；
 * MATCHED 必须差异为 0、DIFFERENT 必须差异非 0、非 MATCHED 需差异原因；关闭始终要求差异原因；
 * OPEN → CONFIRMED/CLOSED，CONFIRMED → CLOSED，CLOSED 终态；确认/关闭记录 handled_by/handled_at；
 * 公司隔离、幂等回放、审计与 CAS 守卫。
 */
class ExpenseReconciliationGuardTest extends ExpenseFinanceGuardTestBase {

    private static final String BIZ = ExpenseFinanceConstants.BIZ_RECONCILIATION;

    private ExpenseReconciliationMapper reconciliationMapper;
    private ExpenseFinanceBatchMapper batchMapper;
    private AuditTrail auditTrail;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private BusinessNumberGenerator numberGenerator;
    private ExpenseReconciliationServiceImpl service;

    @BeforeEach
    void setUp() {
        reconciliationMapper = mock(ExpenseReconciliationMapper.class);
        batchMapper = mock(ExpenseFinanceBatchMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        ExpenseReconciliationTxService realTx = new ExpenseReconciliationTxService(
                reconciliationMapper, auditTrail, idempotencyGuard, numberGenerator);
        service = new ExpenseReconciliationServiceImpl(realTx, reconciliationMapper, batchMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(numberGenerator.next("GAD_EXPENSE_RECONCILIATION", null))
                .thenReturn("GAD-ERC000001");
        when(reconciliationMapper.insert(any(ExpenseReconciliation.class)))
                .thenAnswer(invocation -> {
                    ExpenseReconciliation entity = invocation.getArgument(0);
                    entity.setId(7001L);
                    return 1;
                });
        when(reconciliationMapper.update(isNull(), any())).thenReturn(1);
    }

    private static ExpenseFinanceBatch batch(long id, long companyId, String currency) {
        ExpenseFinanceBatch batch = new ExpenseFinanceBatch();
        batch.setId(id);
        batch.setCompanyId(companyId);
        batch.setBatchNo("GAD-EFB000001");
        batch.setCurrencyCode(currency);
        batch.setBatchStatus("READY");
        return batch;
    }

    private static ExpenseReconciliationRequest request(String type) {
        ExpenseReconciliationRequest request = new ExpenseReconciliationRequest();
        request.setCompanyId(1L);
        request.setReconciliationType(type);
        request.setCurrencyCode("cny");
        request.setInternalAmount(new BigDecimal("100"));
        request.setExternalAmount(new BigDecimal("100"));
        request.setReconciliationResult("matched");
        return request;
    }

    private static ExpenseReconciliation recon(long id, long companyId, String result,
                                               String status, String reason) {
        ExpenseReconciliation recon = new ExpenseReconciliation();
        recon.setId(id);
        recon.setCompanyId(companyId);
        recon.setReconciliationNo("GAD-ERC000001");
        recon.setReconciliationType("PERIOD");
        recon.setAccountingPeriod("2026-01");
        recon.setInternalAmount(new BigDecimal("100.000000"));
        recon.setExternalAmount(new BigDecimal("90.000000"));
        recon.setDifferenceAmount(new BigDecimal("10.000000"));
        recon.setCurrencyCode("CNY");
        recon.setReconciliationResult(result);
        recon.setReconciliationStatus(status);
        recon.setDifferenceReason(reason);
        recon.setCreatedAt(LocalDateTime.of(2026, 1, 31, 9, 0));
        return recon;
    }

    private static void assertServiceMessage(String expected, org.junit.jupiter.api.function.Executable call) {
        ServiceException ex = assertThrows(ServiceException.class, call);
        assertTrue(ex.getMessage().contains(expected), "实际消息：" + ex.getMessage());
    }

    @Test
    void create_periodMatchedComputesZeroDifferenceAndAudits() {
        ExpenseReconciliationRequest request = request("period");
        request.setAccountingPeriod("2026-01");
        String id = service.create(request, "k");
        assertEquals("7001", id);
        ArgumentCaptor<ExpenseReconciliation> captor =
                ArgumentCaptor.forClass(ExpenseReconciliation.class);
        verify(reconciliationMapper).insert(captor.capture());
        ExpenseReconciliation saved = captor.getValue();
        assertEquals("GAD-ERC000001", saved.getReconciliationNo());
        assertEquals("PERIOD", saved.getReconciliationType());
        assertEquals("OPEN", saved.getReconciliationStatus());
        assertEquals("MATCHED", saved.getReconciliationResult());
        assertEquals("CNY", saved.getCurrencyCode());
        assertEquals(0, BigDecimal.ZERO.compareTo(saved.getDifferenceAmount()));
        assertNull(saved.getHandledBy());
        assertNull(saved.getHandledAt());
        assertNotNull(saved.getCreatedAt());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(7001L), eq(StatusLog.DIM_BUSINESS),
                isNull(), eq("OPEN"), eq("CREATE"), eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(7001L), eq(1L), eq(2L));
    }

    @Test
    void create_batchTypeValidatesCacheBatchCurrencyAndComputesSignedDifference() {
        ExpenseReconciliationRequest request = request("batch");
        request.setBatchId(5001L);
        request.setInternalAmount(new BigDecimal("90"));
        request.setExternalAmount(new BigDecimal("100"));
        request.setReconciliationResult("different");
        request.setDifferenceReason("汇率差异");
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "CNY"));
        String id = service.create(request, "k");
        assertEquals("7001", id);
        ArgumentCaptor<ExpenseReconciliation> captor =
                ArgumentCaptor.forClass(ExpenseReconciliation.class);
        verify(reconciliationMapper).insert(captor.capture());
        ExpenseReconciliation saved = captor.getValue();
        assertEquals("BATCH", saved.getReconciliationType());
        assertEquals("DIFFERENT", saved.getReconciliationResult());
        assertEquals("汇率差异", saved.getDifferenceReason());
        assertEquals(0, new BigDecimal("-10").compareTo(saved.getDifferenceAmount()));
        assertEquals(5001L, saved.getBatchId());
    }

    @Test
    void create_expenseTypeAllowsNegativeSignedAmountsWithoutBatchOrPeriod() {
        ExpenseReconciliationRequest request = request("expense");
        request.setInternalAmount(new BigDecimal("-5"));
        request.setExternalAmount(new BigDecimal("-10"));
        request.setReconciliationResult("different");
        request.setDifferenceReason("调整");
        String id = service.create(request, "k");
        assertEquals("7001", id);
        ArgumentCaptor<ExpenseReconciliation> captor =
                ArgumentCaptor.forClass(ExpenseReconciliation.class);
        verify(reconciliationMapper).insert(captor.capture());
        assertEquals(0, new BigDecimal("5").compareTo(captor.getValue().getDifferenceAmount()));
        assertNull(captor.getValue().getBatchId());
        assertNull(captor.getValue().getAccountingPeriod());
    }

    @Test
    void create_rejectsManualReconNoAndInvalidType() {
        ExpenseReconciliationRequest manual = request("period");
        manual.setReconciliationNo("GAD-ERC999999");
        assertServiceMessage("对账编号由系统生成，不允许手工指定",
                () -> service.create(manual, "k"));
        verifyNoInteractions(reconciliationMapper);

        ExpenseReconciliationRequest badType = request("foo");
        badType.setAccountingPeriod("2026-01");
        assertServiceMessage("对账类型不正确：FOO", () -> service.create(badType, "k"));
    }

    @Test
    void create_rejectsBatchTypeWithoutBatchIdAndPeriodTypeWithoutPeriod() {
        ExpenseReconciliationRequest batchMissing = request("batch");
        assertServiceMessage("BATCH 类型对账必须指定交接批次ID",
                () -> service.create(batchMissing, "k"));

        ExpenseReconciliationRequest periodMissing = request("period");
        assertServiceMessage("PERIOD 类型对账必须指定财务期间",
                () -> service.create(periodMissing, "k"));
    }

    @Test
    void create_rejectsCrossCompanyBatchAndBatchCurrencyMismatch() {
        ExpenseReconciliationRequest request = request("batch");
        request.setBatchId(5001L);
        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 2L, "CNY"));
        assertServiceMessage("交接批次不存在或无权访问", () -> service.create(request, "k"));

        when(batchMapper.selectById(5001L)).thenReturn(batch(5001L, 1L, "USD"));
        assertServiceMessage("对账币种必须与交接批次币种一致",
                () -> service.create(request, "k"));
    }

    @Test
    void create_rejectsMatchedNonZeroDifferenceAndDifferentZeroDifference() {
        ExpenseReconciliationRequest matched = request("period");
        matched.setAccountingPeriod("2026-01");
        matched.setInternalAmount(new BigDecimal("100"));
        matched.setExternalAmount(new BigDecimal("99"));
        matched.setReconciliationResult("matched");
        assertServiceMessage("对账结果为 MATCHED 时差异金额必须为 0",
                () -> service.create(matched, "k"));

        ExpenseReconciliationRequest different = request("period");
        different.setAccountingPeriod("2026-01");
        different.setReconciliationResult("different");
        different.setDifferenceReason("差异");
        assertServiceMessage("对账结果为 DIFFERENT 时差异金额不能为 0",
                () -> service.create(different, "k"));
    }

    @Test
    void create_rejectsNonMatchedWithoutReasonAndAllowsMatchedWithoutReason() {
        ExpenseReconciliationRequest missingReason = request("period");
        missingReason.setAccountingPeriod("2026-01");
        missingReason.setInternalAmount(new BigDecimal("100"));
        missingReason.setExternalAmount(new BigDecimal("98"));
        missingReason.setReconciliationResult("different");
        assertServiceMessage("非 MATCHED 对账记录必须填写差异原因",
                () -> service.create(missingReason, "k"));

        ExpenseReconciliationRequest matched = request("period");
        matched.setAccountingPeriod("2026-01");
        assertEquals("7001", service.create(matched, "k"));
    }

    @Test
    void create_rejectsInvalidCurrencyAndAmountScale() {
        ExpenseReconciliationRequest noCurrency = request("period");
        noCurrency.setAccountingPeriod("2026-01");
        noCurrency.setCurrencyCode(null);
        assertServiceMessage("币种不能为空", () -> service.create(noCurrency, "k"));

        ExpenseReconciliationRequest excessScale = request("period");
        excessScale.setAccountingPeriod("2026-01");
        excessScale.setInternalAmount(new BigDecimal("1.1234567"));
        assertServiceMessage("GAD金额小数位超长，最多 6 位",
                () -> service.create(excessScale, "k"));

        ExpenseReconciliationRequest missingAmount = request("period");
        missingAmount.setAccountingPeriod("2026-01");
        missingAmount.setExternalAmount(null);
        assertServiceMessage("财务系统金额不能为空",
                () -> service.create(missingAmount, "k"));
    }

    @Test
    void create_replaysIdempotentResultAndTranslatesDuplicateNumber() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(7001L);
        ExpenseReconciliationRequest request = request("period");
        request.setAccountingPeriod("2026-01");
        assertEquals("7001", service.create(request, "k"));
        verify(numberGenerator, never()).next(anyString(), any());
        verify(reconciliationMapper, never()).insert(any(ExpenseReconciliation.class));

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString()))
                .thenReturn(null);
        when(reconciliationMapper.insert(any(ExpenseReconciliation.class)))
                .thenThrow(new DuplicateKeyException("dup"));
        assertServiceMessage("对账编号已存在", () -> service.create(request, "k"));
    }

    @Test
    void confirm_openToConfirmedRecordsHandlerAndAudits() {
        ExpenseReconciliation current = recon(7001L, 1L, "DIFFERENT", "OPEN", "差异原因");
        when(reconciliationMapper.selectById(7001L)).thenReturn(current);
        when(reconciliationMapper.lockById(7001L)).thenReturn(current);
        ExpenseReconciliationVO vo = service.confirm(1L, 7001L, null, null, "k");
        assertEquals("CONFIRMED", vo.getReconciliationStatus());
        assertEquals("差异原因", vo.getDifferenceReason());
        assertEquals("2", vo.getHandledBy());
        assertNotNull(vo.getHandledAt());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(7001L), eq(StatusLog.DIM_BUSINESS),
                eq("OPEN"), eq("CONFIRMED"), eq("CONFIRM"), eq(operator), anyString());
        verify(idempotencyGuard).record(eq(BIZ), eq("k"), anyString(), eq(7001L), eq(1L), eq(2L));
    }

    @Test
    void confirm_requiresReasonForNonMatchedAndAcceptsProvidedReason() {
        ExpenseReconciliation missing = recon(7001L, 1L, "DIFFERENT", "OPEN", null);
        when(reconciliationMapper.selectById(7001L)).thenReturn(missing);
        assertServiceMessage("非 MATCHED 对账记录必须填写差异原因",
                () -> service.confirm(1L, 7001L, null, null, "k"));

        ExpenseReconciliation current = recon(7001L, 1L, "DIFFERENT", "OPEN", null);
        when(reconciliationMapper.selectById(7001L)).thenReturn(current);
        when(reconciliationMapper.lockById(7001L)).thenReturn(current);
        ExpenseReconciliationVO vo = service.confirm(1L, 7001L, "补充差异原因", null, "k");
        assertEquals("CONFIRMED", vo.getReconciliationStatus());
        assertEquals("补充差异原因", vo.getDifferenceReason());
    }

    @Test
    void confirm_matchedAllowsNoReason() {
        ExpenseReconciliation current = recon(7001L, 1L, "MATCHED", "OPEN", null);
        when(reconciliationMapper.selectById(7001L)).thenReturn(current);
        when(reconciliationMapper.lockById(7001L)).thenReturn(current);
        ExpenseReconciliationVO vo = service.confirm(1L, 7001L, null, null, "k");
        assertEquals("CONFIRMED", vo.getReconciliationStatus());
        assertNull(vo.getDifferenceReason());
    }

    @Test
    void confirm_rejectsNonOpenStatus() {
        when(reconciliationMapper.selectById(7001L))
                .thenReturn(recon(7001L, 1L, "DIFFERENT", "CONFIRMED", "差异"));
        assertServiceMessage("仅 OPEN 状态对账记录允许确认：CONFIRMED",
                () -> service.confirm(1L, 7001L, null, null, "k"));
    }

    @Test
    void close_openOrConfirmedRequiresDifferenceReasonAndRecordsHandler() {
        ExpenseReconciliation noReason = recon(7001L, 1L, "MATCHED", "OPEN", null);
        when(reconciliationMapper.selectById(7001L)).thenReturn(noReason);
        assertServiceMessage("关闭对账记录必须填写差异原因",
                () -> service.close(1L, 7001L, null, null, "k"));

        ExpenseReconciliation open = recon(7001L, 1L, "MATCHED", "OPEN", null);
        when(reconciliationMapper.selectById(7001L)).thenReturn(open);
        when(reconciliationMapper.lockById(7001L)).thenReturn(open);
        ExpenseReconciliationVO closedFromOpen = service.close(1L, 7001L, "结案说明", null, "k");
        assertEquals("CLOSED", closedFromOpen.getReconciliationStatus());
        assertEquals("结案说明", closedFromOpen.getDifferenceReason());
        assertEquals("2", closedFromOpen.getHandledBy());
        assertNotNull(closedFromOpen.getHandledAt());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(7001L), eq(StatusLog.DIM_BUSINESS),
                eq("OPEN"), eq("CLOSED"), eq("CLOSE"), eq(operator), anyString());

        ExpenseReconciliation confirmed = recon(7001L, 1L, "DIFFERENT", "CONFIRMED", "差异原因");
        when(reconciliationMapper.selectById(7001L)).thenReturn(confirmed);
        when(reconciliationMapper.lockById(7001L)).thenReturn(confirmed);
        ExpenseReconciliationVO closedFromConfirmed = service.close(1L, 7001L, null, null, "k");
        assertEquals("CLOSED", closedFromConfirmed.getReconciliationStatus());
        assertEquals("差异原因", closedFromConfirmed.getDifferenceReason());
        verify(auditTrail).logStatus(eq(1L), eq(BIZ), eq(7001L), eq(StatusLog.DIM_BUSINESS),
                eq("CONFIRMED"), eq("CLOSED"), eq("CLOSE"), eq(operator), anyString());
    }

    @Test
    void close_rejectsClosedTerminalStatus() {
        when(reconciliationMapper.selectById(7001L))
                .thenReturn(recon(7001L, 1L, "DIFFERENT", "CLOSED", "差异"));
        assertServiceMessage("当前对账状态不允许关闭：CLOSED",
                () -> service.close(1L, 7001L, null, null, "k"));
    }

    @Test
    void detail_andPage_areCompanyIsolatedAndValidated() {
        when(reconciliationMapper.selectById(7001L))
                .thenReturn(recon(7001L, 2L, "DIFFERENT", "OPEN", "差异"));
        assertServiceMessage("对账记录不存在", () -> service.detail(1L, 7001L));

        when(reconciliationMapper.selectById(7001L))
                .thenReturn(recon(7001L, 1L, "DIFFERENT", "OPEN", "差异"));
        ExpenseReconciliationVO vo = service.detail(1L, 7001L);
        assertEquals("7001", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-ERC000001", vo.getReconciliationNo());
        assertEquals("10.000000", vo.getDifferenceAmount());

        ExpenseReconciliationQuery badResult = new ExpenseReconciliationQuery();
        badResult.setCompanyId(1L);
        badResult.setReconciliationResult("BAD");
        assertServiceMessage("对账结果不正确：BAD", () -> service.page(badResult));

        Page<ExpenseReconciliation> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(recon(7001L, 1L, "MATCHED", "OPEN", null)));
        when(reconciliationMapper.selectPage(any(), any())).thenReturn(page);
        ExpenseReconciliationQuery query = new ExpenseReconciliationQuery();
        query.setCompanyId(1L);
        query.setReconciliationType("period");
        query.setReconciliationStatus("open");
        query.setKeyword("GAD");
        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        assertEquals("MATCHED", result.getRecords().get(0).getReconciliationResult());
    }

    @Test
    void confirm_replaysIdempotentResultWithoutUpdates() {
        when(idempotencyGuard.findReplayResult(eq(BIZ), eq("k"), anyString())).thenReturn(7001L);
        when(reconciliationMapper.selectById(7001L))
                .thenReturn(recon(7001L, 1L, "DIFFERENT", "CONFIRMED", "差异"));
        ExpenseReconciliationVO vo = service.confirm(1L, 7001L, null, null, "k");
        assertEquals("CONFIRMED", vo.getReconciliationStatus());
        verify(reconciliationMapper, never()).lockById(any());
        verify(reconciliationMapper, never()).update(isNull(), any());
    }

    @Test
    void stateMachine_reconciliationMatrix() {
        assertTrue(ExpenseFinanceConstants.canReconTransit("OPEN", "CONFIRMED"));
        assertTrue(ExpenseFinanceConstants.canReconTransit("OPEN", "CLOSED"));
        assertTrue(ExpenseFinanceConstants.canReconTransit("CONFIRMED", "CLOSED"));
        assertTrue(!ExpenseFinanceConstants.canReconTransit("CONFIRMED", "OPEN"));
        assertTrue(!ExpenseFinanceConstants.canReconTransit("CLOSED", "OPEN"));
        assertTrue(!ExpenseFinanceConstants.canReconTransit("CLOSED", "CONFIRMED"));
        assertTrue(!ExpenseFinanceConstants.canReconTransit(null, "CLOSED"));
    }
}
