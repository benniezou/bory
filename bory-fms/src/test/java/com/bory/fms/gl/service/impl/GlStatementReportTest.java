package com.bory.fms.gl.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FinanceConstants;
import com.bory.fms.gl.domain.GlBalance;
import com.bory.fms.gl.domain.GlPeriod;
import com.bory.fms.gl.domain.dto.BalanceSheetReport;
import com.bory.fms.gl.domain.dto.CashFlowReport;
import com.bory.fms.gl.domain.dto.IncomeStatementReport;
import com.bory.fms.gl.mapper.GlBalanceMapper;
import com.bory.fms.gl.mapper.GlLedgerMapper;
import com.bory.fms.gl.mapper.GlPeriodMapper;
import com.bory.fms.gl.service.ISubjectService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 财务报表口径：资产负债表（年初/期末、备抵净额、存货含成本类、
 * 未分配利润含本年累计损益）、利润表（本期/本年累计、红字冲销）、
 * 现金流量表（项目 × 流入流出、三类小计与净增加额）。
 */
@ExtendWith(MockitoExtension.class)
class GlStatementReportTest
{
    private static final Long PERIOD_ID = 20L;

    private static final Integer FISCAL_YEAR = 2026;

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
    void balanceSheetCarriesYtdProfitIntoUndistributedProfit()
    {
        when(periodMapper.selectById(PERIOD_ID)).thenReturn(period(2));
        when(balanceMapper.selectViewByFiscalYear(eq(FISCAL_YEAR), isNull(),
                eq(FinanceConstants.CURRENCY_CNY))).thenReturn(List.of(
                        yearRow(1, "1001", FinanceConstants.CATEGORY_ASSET,
                                "0", "0", "100", "0", "100", "0"),
                        yearRow(2, "1001", FinanceConstants.CATEGORY_ASSET,
                                "100", "0", "50", "0", "150", "0"),
                        yearRow(1, "4001", FinanceConstants.CATEGORY_EQUITY,
                                "0", "0", "0", "100", "0", "100"),
                        yearRow(2, "4001", FinanceConstants.CATEGORY_EQUITY,
                                "0", "100", "0", "0", "0", "100"),
                        yearRow(2, "6001", FinanceConstants.CATEGORY_PROFIT,
                                "0", "0", "0", "50", "0", "50")));
        when(ledgerMapper.sumPostedBySubject(eq(FISCAL_YEAR), eq(2), isNull(),
                eq(FinanceConstants.SOURCE_TYPE_CLOSE_CARRY))).thenReturn(List.of(
                        postedRow("6001", FinanceConstants.CATEGORY_PROFIT, "0", "50")));

        BalanceSheetReport report = reportService.balanceSheet(PERIOD_ID);

        assertEquals("2026-02", report.getPeriodName());
        BalanceSheetReport.Line totalAssets = line(report.getAssets(), "TOTAL_ASSETS");
        assertEquals(0, totalAssets.getOpeningAmount().compareTo(BigDecimal.ZERO));
        assertEquals(0, totalAssets.getEndingAmount().compareTo(new BigDecimal("150")));
        // 未结转的损益类余额（6001 本期贷 50）并入未分配利润，期末才平
        BalanceSheetReport.Line undistributed = line(report.getEquity(), "UNDISTRIBUTED_PROFIT");
        assertEquals(0, undistributed.getOpeningAmount().compareTo(BigDecimal.ZERO));
        assertEquals(0, undistributed.getEndingAmount().compareTo(new BigDecimal("50")));
        BalanceSheetReport.Line totalLiabilitiesEquity =
                line(report.getEquity(), "TOTAL_LIABILITIES_EQUITY");
        assertEquals(0, totalLiabilitiesEquity.getEndingAmount().compareTo(new BigDecimal("150")));
        assertTrue(report.isOpeningBalanced());
        assertTrue(report.isEndingBalanced());
    }

    @Test
    void balanceSheetNetsContraAccountsAndCostSubjectsIntoInventory()
    {
        when(periodMapper.selectById(PERIOD_ID)).thenReturn(period(1));
        when(balanceMapper.selectViewByFiscalYear(eq(FISCAL_YEAR), isNull(),
                eq(FinanceConstants.CURRENCY_CNY))).thenReturn(List.of(
                        yearRow(1, "1122", FinanceConstants.CATEGORY_ASSET,
                                "0", "0", "100", "0", "100", "0"),
                        yearRow(1, "1231", FinanceConstants.CATEGORY_ASSET,
                                "0", "0", "0", "10", "0", "10"),
                        yearRow(1, "1401", FinanceConstants.CATEGORY_ASSET,
                                "0", "0", "100", "0", "100", "0"),
                        yearRow(1, "1471", FinanceConstants.CATEGORY_ASSET,
                                "0", "0", "0", "20", "0", "20"),
                        yearRow(1, "5001", FinanceConstants.CATEGORY_COST,
                                "0", "0", "30", "0", "30", "0"),
                        yearRow(1, "4001", FinanceConstants.CATEGORY_EQUITY,
                                "0", "0", "0", "200", "0", "200")));
        when(ledgerMapper.sumPostedBySubject(eq(FISCAL_YEAR), eq(1), isNull(),
                eq(FinanceConstants.SOURCE_TYPE_CLOSE_CARRY))).thenReturn(List.of());

        BalanceSheetReport report = reportService.balanceSheet(PERIOD_ID);

        // 应收账款 = 1122 − 1231；存货 = 1401 − 1471 + 成本类 5001
        assertEquals(0, line(report.getAssets(), "ACCOUNTS_RECEIVABLE")
                .getEndingAmount().compareTo(new BigDecimal("90")));
        assertEquals(0, line(report.getAssets(), "INVENTORY")
                .getEndingAmount().compareTo(new BigDecimal("110")));
        assertEquals(0, line(report.getAssets(), "TOTAL_ASSETS")
                .getEndingAmount().compareTo(new BigDecimal("200")));
        assertTrue(report.isEndingBalanced());
    }

    @Test
    void balanceSheetFlagsUnbalanced()
    {
        when(periodMapper.selectById(PERIOD_ID)).thenReturn(period(1));
        when(balanceMapper.selectViewByFiscalYear(eq(FISCAL_YEAR), isNull(),
                eq(FinanceConstants.CURRENCY_CNY))).thenReturn(List.of(
                        yearRow(1, "1001", FinanceConstants.CATEGORY_ASSET,
                                "0", "0", "100", "0", "100", "0")));
        when(ledgerMapper.sumPostedBySubject(eq(FISCAL_YEAR), eq(1), isNull(),
                eq(FinanceConstants.SOURCE_TYPE_CLOSE_CARRY))).thenReturn(List.of());

        BalanceSheetReport report = reportService.balanceSheet(PERIOD_ID);

        // 年初两段都是零，天然相等；期末资产 100 对负债权益 0，判不平
        assertTrue(report.isOpeningBalanced());
        assertFalse(report.isEndingBalanced());
    }

    @Test
    void balanceSheetRejectsMissingPeriod()
    {
        assertThrows(ServiceException.class, () -> reportService.balanceSheet(null));
        when(periodMapper.selectById(PERIOD_ID)).thenReturn(null);
        assertThrows(ServiceException.class, () -> reportService.balanceSheet(PERIOD_ID));
    }

    @Test
    void incomeStatementComputesStandardLinesWithYtd()
    {
        when(periodMapper.selectById(PERIOD_ID)).thenReturn(period(6));
        when(ledgerMapper.sumPostedBySubject(eq(FISCAL_YEAR), isNull(), eq(PERIOD_ID),
                eq(FinanceConstants.SOURCE_TYPE_CLOSE_CARRY))).thenReturn(List.of(
                        postedRow("6001", FinanceConstants.CATEGORY_PROFIT, "0", "500"),
                        postedRow("6401", FinanceConstants.CATEGORY_PROFIT, "200", "0"),
                        postedRow("6602", FinanceConstants.CATEGORY_PROFIT, "100", "0"),
                        postedRow("6603.01", FinanceConstants.CATEGORY_PROFIT, "20", "0"),
                        postedRow("6801", FinanceConstants.CATEGORY_PROFIT, "30", "0")));
        // 本年累计：期间 1–6 合计；目标期间之后的损益由 SQL 的 period_no 上限排除
        when(ledgerMapper.sumPostedBySubject(eq(FISCAL_YEAR), eq(6), isNull(),
                eq(FinanceConstants.SOURCE_TYPE_CLOSE_CARRY))).thenReturn(List.of(
                        postedRow("6001", FinanceConstants.CATEGORY_PROFIT, "0", "1500"),
                        postedRow("6401", FinanceConstants.CATEGORY_PROFIT, "800", "0"),
                        postedRow("6602", FinanceConstants.CATEGORY_PROFIT, "100", "0"),
                        postedRow("6603.01", FinanceConstants.CATEGORY_PROFIT, "20", "0"),
                        postedRow("6801", FinanceConstants.CATEGORY_PROFIT, "30", "0")));

        IncomeStatementReport report = reportService.incomeStatement(PERIOD_ID);

        IncomeStatementReport.Line revenue = incomeLine(report.getRows(), "REVENUE");
        assertEquals(0, revenue.getCurrentAmount().compareTo(new BigDecimal("500")));
        assertEquals(0, revenue.getYearAmount().compareTo(new BigDecimal("1500")));
        // 财务费用按 6603 前缀匹配到子科目 6603.01
        IncomeStatementReport.Line finance = incomeLine(report.getRows(), "FINANCE_EXPENSE");
        assertEquals(0, finance.getCurrentAmount().compareTo(new BigDecimal("20")));
        // 营业利润 = 500 − 200 − 100 − 20；净利润再减所得税 30
        assertEquals(0, incomeLine(report.getRows(), "OPERATING_PROFIT")
                .getCurrentAmount().compareTo(new BigDecimal("180")));
        assertEquals(0, incomeLine(report.getRows(), "NET_PROFIT")
                .getCurrentAmount().compareTo(new BigDecimal("150")));
        assertEquals(0, incomeLine(report.getRows(), "NET_PROFIT")
                .getYearAmount().compareTo(new BigDecimal("550")));
        // 损益发生额一律排除期末结转凭证，否则结转后利润表会被清零
        verify(ledgerMapper).sumPostedBySubject(FISCAL_YEAR, null, PERIOD_ID,
                FinanceConstants.SOURCE_TYPE_CLOSE_CARRY);
        verify(ledgerMapper).sumPostedBySubject(FISCAL_YEAR, 6, null,
                FinanceConstants.SOURCE_TYPE_CLOSE_CARRY);
    }

    @Test
    void incomeStatementRedReversalReducesRevenue()
    {
        when(periodMapper.selectById(PERIOD_ID)).thenReturn(period(1));
        when(ledgerMapper.sumPostedBySubject(eq(FISCAL_YEAR), isNull(), eq(PERIOD_ID),
                eq(FinanceConstants.SOURCE_TYPE_CLOSE_CARRY))).thenReturn(List.of(
                        postedRow("6001", FinanceConstants.CATEGORY_PROFIT, "40", "100")));
        when(ledgerMapper.sumPostedBySubject(eq(FISCAL_YEAR), eq(1), isNull(),
                eq(FinanceConstants.SOURCE_TYPE_CLOSE_CARRY))).thenReturn(List.of(
                        postedRow("6001", FinanceConstants.CATEGORY_PROFIT, "40", "100")));

        IncomeStatementReport report = reportService.incomeStatement(PERIOD_ID);

        assertEquals(0, incomeLine(report.getRows(), "REVENUE")
                .getCurrentAmount().compareTo(new BigDecimal("60")));
        assertEquals(0, incomeLine(report.getRows(), "NET_PROFIT")
                .getCurrentAmount().compareTo(new BigDecimal("60")));
    }

    @Test
    void cashFlowAggregatesItemsAndSections()
    {
        when(periodMapper.selectById(PERIOD_ID)).thenReturn(period(6));
        when(ledgerMapper.selectCashFlowTotals(eq(FISCAL_YEAR), isNull(), eq(PERIOD_ID)))
                .thenReturn(List.of(
                        cashFlowRow("OI01", "销售商品、提供劳务收到的现金",
                                "OPERATING", "INFLOW", "300", "0"),
                        cashFlowRow("OO01", "购买商品、接受劳务支付的现金",
                                "OPERATING", "OUTFLOW", "0", "120"),
                        cashFlowRow("II01", "收回投资收到的现金",
                                "INVESTING", "INFLOW", "50", "0"),
                        cashFlowRow("FO02", "分配股利、利润或偿付利息支付的现金",
                                "FINANCING", "OUTFLOW", "0", "30")));
        when(ledgerMapper.selectCashFlowTotals(eq(FISCAL_YEAR), eq(6), isNull()))
                .thenReturn(List.of(
                        cashFlowRow("OI01", "销售商品、提供劳务收到的现金",
                                "OPERATING", "INFLOW", "800", "0"),
                        cashFlowRow("OO01", "购买商品、接受劳务支付的现金",
                                "OPERATING", "OUTFLOW", "0", "200")));

        CashFlowReport report = reportService.cashFlow(PERIOD_ID);

        CashFlowReport.Section current = report.getCurrent();
        assertEquals(4, current.getItems().size());
        assertEquals(0, current.getOperatingInflow().compareTo(new BigDecimal("300")));
        assertEquals(0, current.getOperatingOutflow().compareTo(new BigDecimal("120")));
        assertEquals(0, current.getOperatingNet().compareTo(new BigDecimal("180")));
        assertEquals(0, current.getInvestingNet().compareTo(new BigDecimal("50")));
        assertEquals(0, current.getFinancingNet().compareTo(new BigDecimal("-30")));
        assertEquals(0, current.getNetIncrease().compareTo(new BigDecimal("200")));
        assertEquals(0, report.getYearToDate().getOperatingNet().compareTo(new BigDecimal("600")));
        assertEquals(0, report.getYearToDate().getNetIncrease().compareTo(new BigDecimal("600")));
        assertEquals(0, current.getItems().get(0).getAmount().compareTo(new BigDecimal("300")));
        assertEquals("INFLOW", current.getItems().get(0).getDirection());
    }

    @Test
    void cashFlowWithoutTaggedLinesReturnsZeroSections()
    {
        when(periodMapper.selectById(PERIOD_ID)).thenReturn(period(6));
        when(ledgerMapper.selectCashFlowTotals(eq(FISCAL_YEAR), isNull(), eq(PERIOD_ID)))
                .thenReturn(List.of());
        when(ledgerMapper.selectCashFlowTotals(eq(FISCAL_YEAR), eq(6), isNull()))
                .thenReturn(List.of());

        CashFlowReport report = reportService.cashFlow(PERIOD_ID);

        assertTrue(report.getCurrent().getItems().isEmpty());
        assertTrue(report.getYearToDate().getItems().isEmpty());
        assertEquals(0, report.getCurrent().getNetIncrease().compareTo(BigDecimal.ZERO));
        assertEquals(0, report.getYearToDate().getNetIncrease().compareTo(BigDecimal.ZERO));
        verify(ledgerMapper).selectCashFlowTotals(FISCAL_YEAR, null, PERIOD_ID);
        verify(ledgerMapper).selectCashFlowTotals(FISCAL_YEAR, 6, null);
    }

    private static GlPeriod period(int periodNo)
    {
        GlPeriod period = new GlPeriod();
        period.setId(PERIOD_ID);
        period.setFiscalYear(FISCAL_YEAR);
        period.setPeriodNo(periodNo);
        return period;
    }

    private static GlBalance yearRow(int periodNo, String subjectCode, String category,
            String openingDebit, String openingCredit, String periodDebit, String periodCredit,
            String endingDebit, String endingCredit)
    {
        GlBalance row = new GlBalance();
        row.setPeriodNo(periodNo);
        row.setSubjectCode(subjectCode);
        row.setSubjectCategory(category);
        row.setCurrencyCode(FinanceConstants.CURRENCY_CNY);
        row.setOpeningDebit(new BigDecimal(openingDebit));
        row.setOpeningCredit(new BigDecimal(openingCredit));
        row.setPeriodDebit(new BigDecimal(periodDebit));
        row.setPeriodCredit(new BigDecimal(periodCredit));
        row.setEndingDebit(new BigDecimal(endingDebit));
        row.setEndingCredit(new BigDecimal(endingCredit));
        return row;
    }

    private static Map<String, Object> postedRow(String subjectCode, String category,
            String debit, String credit)
    {
        Map<String, Object> row = new HashMap<>();
        row.put("subjectCode", subjectCode);
        row.put("subjectCategory", category);
        row.put("localDebit", new BigDecimal(debit));
        row.put("localCredit", new BigDecimal(credit));
        return row;
    }

    private static Map<String, Object> cashFlowRow(String itemCode, String itemName,
            String category, String direction, String debit, String credit)
    {
        Map<String, Object> row = new HashMap<>();
        row.put("itemCode", itemCode);
        row.put("itemName", itemName);
        row.put("cashFlowCategory", category);
        row.put("direction", direction);
        row.put("localDebit", new BigDecimal(debit));
        row.put("localCredit", new BigDecimal(credit));
        return row;
    }

    private static BalanceSheetReport.Line line(List<BalanceSheetReport.Line> lines, String code)
    {
        return lines.stream().filter(line -> code.equals(line.getCode())).findFirst()
                .orElseThrow(() -> new AssertionError("missing balance line: " + code));
    }

    private static IncomeStatementReport.Line incomeLine(List<IncomeStatementReport.Line> lines,
            String code)
    {
        return lines.stream().filter(line -> code.equals(line.getCode())).findFirst()
                .orElseThrow(() -> new AssertionError("missing income line: " + code));
    }
}
