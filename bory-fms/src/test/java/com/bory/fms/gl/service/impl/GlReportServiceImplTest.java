package com.bory.fms.gl.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FinanceConstants;
import com.bory.fms.gl.domain.GlBalance;
import com.bory.fms.gl.domain.GlLedger;
import com.bory.fms.gl.domain.GlPeriod;
import com.bory.fms.gl.domain.GlSubject;
import com.bory.fms.gl.domain.dto.GeneralLedgerReport;
import com.bory.fms.gl.domain.dto.SubsidiaryLedgerReport;
import com.bory.fms.gl.domain.dto.TrialBalanceReport;
import com.bory.fms.gl.mapper.GlBalanceMapper;
import com.bory.fms.gl.mapper.GlLedgerMapper;
import com.bory.fms.gl.mapper.GlPeriodMapper;
import com.bory.fms.gl.service.ISubjectService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 总账报表口径：合计与平衡判定、默认本位币、零行过滤、期初取数以
 * 及明细账"期初 + 逐行净额"余额推进（含方向翻转）。
 */
@ExtendWith(MockitoExtension.class)
class GlReportServiceImplTest
{
    private static final Long PERIOD_ID = 10L;
    private static final Long SUBJECT_ID = 1001L;

    @Mock
    private GlBalanceMapper balanceMapper;

    @Mock
    private GlLedgerMapper ledgerMapper;

    @Mock
    private GlPeriodMapper periodMapper;

    @Mock
    private ISubjectService subjectService;

    @InjectMocks
    private GlReportServiceImpl reportService;

    @Test
    void trialBalanceSumsAndDetectsBalanced()
    {
        when(periodMapper.selectById(PERIOD_ID)).thenReturn(period());
        when(subjectService.selectAll(false)).thenReturn(List.of());
        when(balanceMapper.selectViewByPeriod(PERIOD_ID, null, FinanceConstants.CURRENCY_CNY))
                .thenReturn(List.of(
                        balance("1001", "库存现金", "105.00", "0", "50.00", "10.00", "140.00", "0"),
                        balance("2202", "应付账款", "0", "105.00", "10.00", "50.00", "0", "140.00")));

        TrialBalanceReport report = reportService.trialBalance(PERIOD_ID, null, null, true);

        assertEquals(2, report.getRows().size());
        assertEquals(0, report.getTotalOpeningDebit().compareTo(new BigDecimal("105")));
        assertEquals(0, report.getTotalOpeningCredit().compareTo(new BigDecimal("105")));
        assertEquals(0, report.getTotalPeriodDebit().compareTo(new BigDecimal("60")));
        assertEquals(0, report.getTotalPeriodCredit().compareTo(new BigDecimal("60")));
        assertEquals(0, report.getTotalEndingDebit().compareTo(new BigDecimal("140")));
        assertEquals(0, report.getTotalEndingCredit().compareTo(new BigDecimal("140")));
        assertTrue(report.isBalanced());
        assertEquals("2026-12", report.getPeriodName());
        assertEquals(FinanceConstants.CURRENCY_CNY, report.getCurrencyCode());
    }

    @Test
    void trialBalanceDetectsUnbalanced()
    {
        when(periodMapper.selectById(PERIOD_ID)).thenReturn(period());
        when(subjectService.selectAll(false)).thenReturn(List.of());
        when(balanceMapper.selectViewByPeriod(PERIOD_ID, null, FinanceConstants.CURRENCY_CNY))
                .thenReturn(List.of(
                        balance("1001", "库存现金", "100.00", "0", "50.00", "0", "150.00", "0"),
                        balance("2202", "应付账款", "0", "100.00", "0", "49.00", "0", "149.00")));

        TrialBalanceReport report = reportService.trialBalance(PERIOD_ID, null, null, true);

        assertFalse(report.isBalanced());
    }

    @Test
    void trialBalanceFiltersAllZeroRowsWhenRequested()
    {
        when(periodMapper.selectById(PERIOD_ID)).thenReturn(period());
        when(subjectService.selectAll(false)).thenReturn(List.of());
        when(balanceMapper.selectViewByPeriod(PERIOD_ID, null, FinanceConstants.CURRENCY_CNY))
                .thenReturn(List.of(
                        balance("1001", "库存现金", "10.00", "0", "0", "0", "10.00", "0"),
                        balance("6602", "管理费用", "0", "0", "0", "0", "0", "0")));

        TrialBalanceReport filtered = reportService.trialBalance(PERIOD_ID, null, null, true);
        assertEquals(1, filtered.getRows().size());
        assertEquals("1001", filtered.getRows().get(0).getSubjectCode());

        TrialBalanceReport full = reportService.trialBalance(PERIOD_ID, null, null, false);
        assertEquals(2, full.getRows().size());
    }

    @Test
    void trialBalanceRejectsMissingPeriod()
    {
        assertThrows(ServiceException.class,
                () -> reportService.trialBalance(null, null, null, true));
        when(periodMapper.selectById(PERIOD_ID)).thenReturn(null);
        assertThrows(ServiceException.class,
                () -> reportService.trialBalance(PERIOD_ID, null, null, true));
    }

    @Test
    void generalLedgerRequiresFiscalYear()
    {
        assertThrows(ServiceException.class,
                () -> reportService.generalLedger(null, SUBJECT_ID, null));
    }

    @Test
    @SuppressWarnings("unchecked")
    void generalLedgerExpandsSubjectTreeAndQueriesYear()
    {
        when(subjectService.selectAll(false)).thenReturn(List.of(
                subject(1L, null, "1000", "DEBIT"),
                subject(SUBJECT_ID, 1L, "1001", "DEBIT")));
        GlBalance january = balance("1001", "库存现金", "0", "0", "1.00", "0", "1.00", "0");
        january.setPeriodNo(1);
        GlBalance december = balance("1001", "库存现金", "1.00", "0", "2.00", "0", "3.00", "0");
        december.setPeriodNo(12);
        when(balanceMapper.selectViewByFiscalYear(eq(2026), any(), eq(FinanceConstants.CURRENCY_CNY)))
                .thenReturn(List.of(january, december));

        GeneralLedgerReport report = reportService.generalLedger(2026, 1L, null);

        ArgumentCaptor<List<Long>> subjectIdsCaptor = ArgumentCaptor.forClass(List.class);
        verify(balanceMapper).selectViewByFiscalYear(eq(2026), subjectIdsCaptor.capture(),
                eq(FinanceConstants.CURRENCY_CNY));
        assertEquals(List.of(1L, SUBJECT_ID), subjectIdsCaptor.getValue());
        assertEquals(2, report.getRows().size());
        assertEquals(Integer.valueOf(1), report.getRows().get(0).getPeriodNo());
        assertEquals(Integer.valueOf(12), report.getRows().get(1).getPeriodNo());
    }

    @Test
    void detailLedgerMergedModeUsesLocalAmountsAndCnyOpening()
    {
        when(periodMapper.selectById(PERIOD_ID)).thenReturn(period());
        when(subjectService.selectById(SUBJECT_ID)).thenReturn(subject(SUBJECT_ID, null, "1001", "DEBIT"));
        GlBalance opening = balance("1001", "库存现金", "100.00", "0", "0", "0", "100.00", "0");
        when(balanceMapper.selectOneByKey(PERIOD_ID, SUBJECT_ID, FinanceConstants.CURRENCY_CNY))
                .thenReturn(opening);
        GlLedger debitLine = ledger("2026-12-05", "V-001", 1, FinanceConstants.CURRENCY_CNY,
                "7.00", "0", "50.00", "0", "收到货款");
        GlLedger creditLine = ledger("2026-12-06", "V-002", 1, "USD",
                "7.00", "0", "0", "30.00", "支付费用");
        when(ledgerMapper.selectDetailBySubject(PERIOD_ID, SUBJECT_ID, null))
                .thenReturn(List.of(debitLine, creditLine));

        SubsidiaryLedgerReport report = reportService.subsidiaryLedger(PERIOD_ID, SUBJECT_ID, null);

        assertNull(report.getCurrencyCode());
        assertEquals(FinanceConstants.DIRECTION_DEBIT, report.getOpeningDirection());
        assertEquals(0, report.getOpeningBalance().compareTo(new BigDecimal("100")));
        assertEquals(2, report.getRows().size());
        assertEquals(0, report.getRows().get(0).getBalance().compareTo(new BigDecimal("150")));
        assertEquals(0, report.getRows().get(1).getBalance().compareTo(new BigDecimal("120")));
        assertEquals(FinanceConstants.DIRECTION_DEBIT, report.getRows().get(1).getDirection());
        // 合并口径：外币行的余额推进用本地金额（50 借、30 贷），原币金额原样透出
        assertEquals(0, report.getRows().get(1).getDebitAmount().compareTo(new BigDecimal("7")));
        assertEquals(0, report.getRows().get(1).getLocalCreditAmount().compareTo(new BigDecimal("30")));
        assertEquals(0, report.getClosingBalance().compareTo(new BigDecimal("120")));
        assertEquals(FinanceConstants.DIRECTION_DEBIT, report.getClosingDirection());
    }

    @Test
    void detailLedgerSingleCurrencyUsesOriginalAmounts()
    {
        when(periodMapper.selectById(PERIOD_ID)).thenReturn(period());
        when(subjectService.selectById(SUBJECT_ID)).thenReturn(subject(SUBJECT_ID, null, "1001", "DEBIT"));
        GlBalance opening = balance("1001", "库存现金", "10.00", "0", "0", "0", "10.00", "0");
        when(balanceMapper.selectOneByKey(PERIOD_ID, SUBJECT_ID, "USD")).thenReturn(opening);
        GlLedger line = ledger("2026-12-05", "V-001", 1, "USD",
                "5.00", "0", "35.00", "0", "外币收款");
        when(ledgerMapper.selectDetailBySubject(PERIOD_ID, SUBJECT_ID, "USD"))
                .thenReturn(List.of(line));

        SubsidiaryLedgerReport report = reportService.subsidiaryLedger(PERIOD_ID, SUBJECT_ID, "USD");

        assertEquals("USD", report.getCurrencyCode());
        assertEquals(0, report.getOpeningBalance().compareTo(new BigDecimal("10")));
        assertEquals(0, report.getRows().get(0).getBalance().compareTo(new BigDecimal("15")));
        assertEquals(0, report.getClosingBalance().compareTo(new BigDecimal("15")));
    }

    @Test
    void detailLedgerBalanceDirectionFlipsWhenNetCrossesZero()
    {
        when(periodMapper.selectById(PERIOD_ID)).thenReturn(period());
        when(subjectService.selectById(SUBJECT_ID)).thenReturn(subject(SUBJECT_ID, null, "2202", "CREDIT"));
        GlBalance opening = balance("2202", "应付账款", "0", "50.00", "0", "0", "0", "50.00");
        when(balanceMapper.selectOneByKey(PERIOD_ID, SUBJECT_ID, FinanceConstants.CURRENCY_CNY))
                .thenReturn(opening);
        GlLedger line = ledger("2026-12-05", "V-009", 2, FinanceConstants.CURRENCY_CNY,
                "80.00", "0", "80.00", "0", "冲销应付");
        when(ledgerMapper.selectDetailBySubject(PERIOD_ID, SUBJECT_ID, null))
                .thenReturn(List.of(line));

        SubsidiaryLedgerReport report = reportService.subsidiaryLedger(PERIOD_ID, SUBJECT_ID, null);

        assertEquals(FinanceConstants.DIRECTION_CREDIT, report.getOpeningDirection());
        assertEquals(0, report.getOpeningBalance().compareTo(new BigDecimal("50")));
        // 期初贷 50，本期借 80 → 净借 30，方向翻转
        assertEquals(FinanceConstants.DIRECTION_DEBIT, report.getRows().get(0).getDirection());
        assertEquals(0, report.getRows().get(0).getBalance().compareTo(new BigDecimal("30")));
        assertEquals(FinanceConstants.DIRECTION_DEBIT, report.getClosingDirection());
        assertEquals(2, report.getRows().get(0).getLineNo());
    }

    @Test
    void detailLedgerRejectsMissingSubject()
    {
        when(periodMapper.selectById(PERIOD_ID)).thenReturn(period());
        assertThrows(ServiceException.class,
                () -> reportService.subsidiaryLedger(PERIOD_ID, null, null));
        when(subjectService.selectById(SUBJECT_ID)).thenReturn(null);
        assertThrows(ServiceException.class,
                () -> reportService.subsidiaryLedger(PERIOD_ID, SUBJECT_ID, null));
    }

    @Test
    void detailLedgerWithoutOpeningRowStartsFromZeroAndUsesSubjectDirection()
    {
        when(periodMapper.selectById(PERIOD_ID)).thenReturn(period());
        when(subjectService.selectById(SUBJECT_ID)).thenReturn(subject(SUBJECT_ID, null, "1001", "DEBIT"));
        when(balanceMapper.selectOneByKey(PERIOD_ID, SUBJECT_ID, FinanceConstants.CURRENCY_CNY))
                .thenReturn(null);
        when(ledgerMapper.selectDetailBySubject(PERIOD_ID, SUBJECT_ID, null)).thenReturn(List.of());

        SubsidiaryLedgerReport report = reportService.subsidiaryLedger(PERIOD_ID, SUBJECT_ID, null);

        assertEquals(FinanceConstants.DIRECTION_DEBIT, report.getOpeningDirection());
        assertEquals(0, report.getOpeningBalance().compareTo(BigDecimal.ZERO));
        assertEquals(0, report.getClosingBalance().compareTo(BigDecimal.ZERO));
        assertTrue(report.getRows().isEmpty());
        verify(balanceMapper).selectOneByKey(PERIOD_ID, SUBJECT_ID, FinanceConstants.CURRENCY_CNY);
        verify(ledgerMapper).selectDetailBySubject(eq(PERIOD_ID), eq(SUBJECT_ID), isNull());
    }

    private static GlPeriod period()
    {
        GlPeriod period = new GlPeriod();
        period.setId(PERIOD_ID);
        period.setFiscalYear(2026);
        period.setPeriodNo(12);
        return period;
    }

    private static GlSubject subject(Long id, Long parentId, String code, String direction)
    {
        GlSubject subject = new GlSubject();
        subject.setId(id);
        subject.setParentId(parentId);
        subject.setSubjectCode(code);
        subject.setSubjectName(code + "-名称");
        subject.setBalanceDirection(direction);
        return subject;
    }

    private static GlBalance balance(String code, String name, String openingDebit, String openingCredit,
            String periodDebit, String periodCredit, String endingDebit, String endingCredit)
    {
        GlBalance balance = new GlBalance();
        balance.setSubjectCode(code);
        balance.setSubjectName(name);
        balance.setCurrencyCode(FinanceConstants.CURRENCY_CNY);
        balance.setOpeningDebit(new BigDecimal(openingDebit));
        balance.setOpeningCredit(new BigDecimal(openingCredit));
        balance.setPeriodDebit(new BigDecimal(periodDebit));
        balance.setPeriodCredit(new BigDecimal(periodCredit));
        balance.setEndingDebit(new BigDecimal(endingDebit));
        balance.setEndingCredit(new BigDecimal(endingCredit));
        return balance;
    }

    private static GlLedger ledger(String date, String voucherNo, Integer lineNo, String currency,
            String debit, String credit, String localDebit, String localCredit, String summary)
    {
        GlLedger ledger = new GlLedger();
        ledger.setVoucherDate(LocalDate.parse(date));
        ledger.setVoucherNo(voucherNo);
        ledger.setLineNo(lineNo);
        ledger.setCurrencyCode(currency);
        ledger.setDebitAmount(new BigDecimal(debit));
        ledger.setCreditAmount(new BigDecimal(credit));
        ledger.setLocalDebitAmount(new BigDecimal(localDebit));
        ledger.setLocalCreditAmount(new BigDecimal(localCredit));
        ledger.setSummary(summary);
        return ledger;
    }
}
