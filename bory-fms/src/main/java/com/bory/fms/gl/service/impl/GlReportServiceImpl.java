package com.bory.fms.gl.service.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FinanceConstants;
import com.bory.fms.gl.domain.GlBalance;
import com.bory.fms.gl.domain.GlLedger;
import com.bory.fms.gl.domain.GlPeriod;
import com.bory.fms.gl.domain.GlSubject;
import com.bory.fms.gl.domain.dto.BalanceSheetReport;
import com.bory.fms.gl.domain.dto.CashFlowReport;
import com.bory.fms.gl.domain.dto.GeneralLedgerReport;
import com.bory.fms.gl.domain.dto.IncomeStatementReport;
import com.bory.fms.gl.domain.dto.SubsidiaryLedgerReport;
import com.bory.fms.gl.domain.dto.TrialBalanceReport;
import com.bory.fms.gl.mapper.GlBalanceMapper;
import com.bory.fms.gl.mapper.GlLedgerMapper;
import com.bory.fms.gl.mapper.GlPeriodMapper;
import com.bory.fms.gl.service.IGlReportService;
import com.bory.fms.gl.service.ISubjectService;
import com.bory.fms.support.AmountUtils;
import com.bory.fms.support.PeriodUtils;
import com.bory.fms.gl.support.SubjectTreeUtils;
import org.springframework.stereotype.Service;

@Service
public class GlReportServiceImpl implements IGlReportService
{
    private static final String FLOW_OPERATING = "OPERATING";

    private static final String FLOW_INVESTING = "INVESTING";

    private static final String FLOW_FINANCING = "FINANCING";

    private static final String FLOW_INFLOW = "INFLOW";

    private final GlBalanceMapper balanceMapper;

    private final GlLedgerMapper ledgerMapper;

    private final GlPeriodMapper periodMapper;

    private final ISubjectService subjectService;

    public GlReportServiceImpl(GlBalanceMapper balanceMapper, GlLedgerMapper ledgerMapper,
            GlPeriodMapper periodMapper, ISubjectService subjectService)
    {
        this.balanceMapper = balanceMapper;
        this.ledgerMapper = ledgerMapper;
        this.periodMapper = periodMapper;
        this.subjectService = subjectService;
    }

    @Override
    public TrialBalanceReport trialBalance(Long periodId, Long subjectId, String currencyCode,
            boolean onlyNonZero)
    {
        GlPeriod period = requirePeriod(periodId);
        String currency = currencyOrDefault(currencyCode);
        List<Long> subjectIds = SubjectTreeUtils.selfAndDescendantIds(
                subjectService.selectAll(false), subjectId);
        List<GlBalance> rows = balanceMapper.selectViewByPeriod(periodId, subjectIds, currency);

        TrialBalanceReport report = new TrialBalanceReport();
        report.setPeriodId(periodId);
        report.setPeriodName(PeriodUtils.label(period));
        report.setCurrencyCode(currency);
        List<GlBalance> included = new ArrayList<>();
        BigDecimal openingDebit = BigDecimal.ZERO;
        BigDecimal openingCredit = BigDecimal.ZERO;
        BigDecimal periodDebit = BigDecimal.ZERO;
        BigDecimal periodCredit = BigDecimal.ZERO;
        BigDecimal endingDebit = BigDecimal.ZERO;
        BigDecimal endingCredit = BigDecimal.ZERO;
        for (GlBalance row : rows)
        {
            if (onlyNonZero && isAllZero(row))
            {
                continue;
            }
            included.add(row);
            openingDebit = AmountUtils.add(openingDebit, row.getOpeningDebit());
            openingCredit = AmountUtils.add(openingCredit, row.getOpeningCredit());
            periodDebit = AmountUtils.add(periodDebit, row.getPeriodDebit());
            periodCredit = AmountUtils.add(periodCredit, row.getPeriodCredit());
            endingDebit = AmountUtils.add(endingDebit, row.getEndingDebit());
            endingCredit = AmountUtils.add(endingCredit, row.getEndingCredit());
        }
        report.setRows(included);
        report.setTotalOpeningDebit(openingDebit);
        report.setTotalOpeningCredit(openingCredit);
        report.setTotalPeriodDebit(periodDebit);
        report.setTotalPeriodCredit(periodCredit);
        report.setTotalEndingDebit(endingDebit);
        report.setTotalEndingCredit(endingCredit);
        report.setBalanced(AmountUtils.equals(openingDebit, openingCredit)
                && AmountUtils.equals(periodDebit, periodCredit)
                && AmountUtils.equals(endingDebit, endingCredit));
        return report;
    }

    @Override
    public GeneralLedgerReport generalLedger(Integer fiscalYear, Long subjectId, String currencyCode)
    {
        if (fiscalYear == null)
        {
            throw new ServiceException("会计年度不能为空");
        }
        String currency = currencyOrDefault(currencyCode);
        List<Long> subjectIds = SubjectTreeUtils.selfAndDescendantIds(
                subjectService.selectAll(false), subjectId);
        GeneralLedgerReport report = new GeneralLedgerReport();
        report.setFiscalYear(fiscalYear);
        report.setSubjectId(subjectId);
        report.setCurrencyCode(currency);
        report.setRows(balanceMapper.selectViewByFiscalYear(fiscalYear, subjectIds, currency));
        return report;
    }

    @Override
    public SubsidiaryLedgerReport subsidiaryLedger(Long periodId, Long subjectId, String currencyCode)
    {
        GlPeriod period = requirePeriod(periodId);
        if (subjectId == null)
        {
            throw new ServiceException("科目不能为空");
        }
        GlSubject subject = subjectService.selectById(subjectId);
        if (subject == null)
        {
            throw new ServiceException("科目不存在：" + subjectId);
        }
        boolean merged = currencyCode == null || currencyCode.isBlank();
        String currency = merged ? FinanceConstants.CURRENCY_CNY : currencyCode.trim();
        String baseDirection = subject.getBalanceDirection() == null
                ? FinanceConstants.DIRECTION_DEBIT : subject.getBalanceDirection();

        GlBalance openingRow = balanceMapper.selectOneByKey(periodId, subjectId, currency);
        BigDecimal net = openingRow == null ? BigDecimal.ZERO : AmountUtils.signedNet(
                openingRow.getOpeningDebit(), openingRow.getOpeningCredit());

        SubsidiaryLedgerReport report = new SubsidiaryLedgerReport();
        report.setPeriodId(periodId);
        report.setPeriodName(PeriodUtils.label(period));
        report.setSubjectId(subjectId);
        report.setSubjectCode(subject.getSubjectCode());
        report.setSubjectName(subject.getSubjectName());
        report.setBalanceDirection(baseDirection);
        report.setCurrencyCode(merged ? null : currency);
        report.setOpeningDirection(directionOf(net, baseDirection));
        report.setOpeningBalance(net.abs());

        List<GlLedger> details = ledgerMapper.selectDetailBySubject(periodId, subjectId,
                merged ? null : currency);
        List<SubsidiaryLedgerReport.Row> rows = new ArrayList<>();
        for (GlLedger detail : details)
        {
            BigDecimal debit = merged ? AmountUtils.nvl(detail.getLocalDebitAmount())
                    : AmountUtils.nvl(detail.getDebitAmount());
            BigDecimal credit = merged ? AmountUtils.nvl(detail.getLocalCreditAmount())
                    : AmountUtils.nvl(detail.getCreditAmount());
            net = AmountUtils.add(net, debit.subtract(credit));
            SubsidiaryLedgerReport.Row row = new SubsidiaryLedgerReport.Row();
            row.setVoucherDate(detail.getVoucherDate());
            row.setVoucherNo(detail.getVoucherNo());
            row.setLineNo(detail.getLineNo());
            row.setSummary(detail.getSummary());
            row.setCurrencyCode(detail.getCurrencyCode());
            row.setDebitAmount(AmountUtils.scale(detail.getDebitAmount()));
            row.setCreditAmount(AmountUtils.scale(detail.getCreditAmount()));
            row.setLocalDebitAmount(AmountUtils.scale(detail.getLocalDebitAmount()));
            row.setLocalCreditAmount(AmountUtils.scale(detail.getLocalCreditAmount()));
            row.setDirection(directionOf(net, baseDirection));
            row.setBalance(net.abs());
            rows.add(row);
        }
        report.setRows(rows);
        report.setClosingDirection(directionOf(net, baseDirection));
        report.setClosingBalance(net.abs());
        return report;
    }

    private GlPeriod requirePeriod(Long periodId)
    {
        if (periodId == null)
        {
            throw new ServiceException("期间不能为空");
        }
        GlPeriod period = periodMapper.selectById(periodId);
        if (period == null)
        {
            throw new ServiceException("期间不存在：" + periodId);
        }
        return period;
    }

    private String currencyOrDefault(String currencyCode)
    {
        return currencyCode == null || currencyCode.isBlank()
                ? FinanceConstants.CURRENCY_CNY : currencyCode.trim();
    }

    private boolean isAllZero(GlBalance row)
    {
        return AmountUtils.isZero(row.getOpeningDebit()) && AmountUtils.isZero(row.getOpeningCredit())
                && AmountUtils.isZero(row.getPeriodDebit()) && AmountUtils.isZero(row.getPeriodCredit())
                && AmountUtils.isZero(row.getEndingDebit()) && AmountUtils.isZero(row.getEndingCredit());
    }

    /** 借贷净额天然方向：借正贷负；净额为零时沿用科目方向 */
    private String directionOf(BigDecimal net, String baseDirection)
    {
        if (net.signum() > 0)
        {
            return FinanceConstants.DIRECTION_DEBIT;
        }
        if (net.signum() < 0)
        {
            return FinanceConstants.DIRECTION_CREDIT;
        }
        return baseDirection;
    }

    @Override
    public BalanceSheetReport balanceSheet(Long periodId)
    {
        GlPeriod period = requirePeriod(periodId);
        Integer fiscalYear = period.getFiscalYear();
        Integer periodNo = period.getPeriodNo();
        List<GlBalance> yearRows = balanceMapper.selectViewByFiscalYear(
                fiscalYear, null, FinanceConstants.CURRENCY_CNY);

        Integer firstPeriodNo = null;
        for (GlBalance row : yearRows)
        {
            if (row.getPeriodNo() != null
                    && (firstPeriodNo == null || row.getPeriodNo() < firstPeriodNo))
            {
                firstPeriodNo = row.getPeriodNo();
            }
        }
        Map<String, BigDecimal> openingNets = new HashMap<>();
        Map<String, BigDecimal> endingNets = new HashMap<>();
        for (GlBalance row : yearRows)
        {
            Integer rowPeriodNo = row.getPeriodNo();
            if (rowPeriodNo == null)
            {
                continue;
            }
            if (rowPeriodNo.equals(periodNo))
            {
                accumulate(endingNets, row.getSubjectCode(),
                        AmountUtils.signedNet(row.getEndingDebit(), row.getEndingCredit()));
            }
            if (rowPeriodNo.equals(firstPeriodNo))
            {
                accumulate(openingNets, row.getSubjectCode(),
                        AmountUtils.signedNet(row.getOpeningDebit(), row.getOpeningCredit()));
            }
        }

        // 本年累计损益与本年利润科目期末取明细账并排除结转凭证：
        // 结转会把损益发生额清零并搬进 4103，报表必须还原为结转前的口径
        Map<String, BigDecimal> carryExcludedNets = new HashMap<>();
        BigDecimal ytdProfit = BigDecimal.ZERO;
        for (Map<String, Object> row : ledgerMapper.sumPostedBySubject(fiscalYear, periodNo, null,
                FinanceConstants.SOURCE_TYPE_CLOSE_CARRY))
        {
            BigDecimal debit = toDecimal(row.get("localDebit"));
            BigDecimal credit = toDecimal(row.get("localCredit"));
            if (FinanceConstants.CATEGORY_PROFIT.equals(toText(row.get("subjectCategory"))))
            {
                ytdProfit = AmountUtils.add(ytdProfit, AmountUtils.subtract(credit, debit));
                continue;
            }
            accumulate(carryExcludedNets, toText(row.get("subjectCode")),
                    AmountUtils.signedNet(debit, credit));
        }

        BalanceSheetReport report = new BalanceSheetReport();
        report.setPeriodId(periodId);
        report.setPeriodName(PeriodUtils.label(period));
        report.setFiscalYear(fiscalYear);
        report.setCurrencyCode(FinanceConstants.CURRENCY_CNY);

        BigDecimal monetaryOpening = sumMapped(openingNets, plus("1001"), plus("1002"), plus("1012"));
        BigDecimal monetaryEnding = sumMapped(endingNets, plus("1001"), plus("1002"), plus("1012"));
        BigDecimal receivableOpening = sumMapped(openingNets, plus("1122"), plus("1231"));
        BigDecimal receivableEnding = sumMapped(endingNets, plus("1122"), plus("1231"));
        BigDecimal prepaymentOpening = sumMapped(openingNets, plus("1123"));
        BigDecimal prepaymentEnding = sumMapped(endingNets, plus("1123"));
        BigDecimal otherReceivableOpening = sumMapped(openingNets, plus("1221"));
        BigDecimal otherReceivableEnding = sumMapped(endingNets, plus("1221"));
        BigDecimal inventoryOpening = sumMapped(openingNets,
                plus("1401"), plus("1402"), plus("1403"), plus("1405"), plus("1408"),
                plus("5001"), plus("5101"), plus("5201"), plus("1471"));
        BigDecimal inventoryEnding = sumMapped(endingNets,
                plus("1401"), plus("1402"), plus("1403"), plus("1405"), plus("1408"),
                plus("5001"), plus("5101"), plus("5201"), plus("1471"));
        BigDecimal currentAssetsOpening = sum(monetaryOpening, receivableOpening, prepaymentOpening,
                otherReceivableOpening, inventoryOpening);
        BigDecimal currentAssetsEnding = sum(monetaryEnding, receivableEnding, prepaymentEnding,
                otherReceivableEnding, inventoryEnding);
        BigDecimal fixedAssetsOpening = sumMapped(openingNets, plus("1601"), plus("1602"), plus("1606"));
        BigDecimal fixedAssetsEnding = sumMapped(endingNets, plus("1601"), plus("1602"), plus("1606"));
        BigDecimal constructionOpening = sumMapped(openingNets, plus("1604"));
        BigDecimal constructionEnding = sumMapped(endingNets, plus("1604"));
        BigDecimal intangibleOpening = sumMapped(openingNets, plus("1701"), plus("1702"));
        BigDecimal intangibleEnding = sumMapped(endingNets, plus("1701"), plus("1702"));
        BigDecimal longTermPrepaidOpening = sumMapped(openingNets, plus("1801"));
        BigDecimal longTermPrepaidEnding = sumMapped(endingNets, plus("1801"));
        BigDecimal nonCurrentAssetsOpening = sum(fixedAssetsOpening, constructionOpening,
                intangibleOpening, longTermPrepaidOpening);
        BigDecimal nonCurrentAssetsEnding = sum(fixedAssetsEnding, constructionEnding,
                intangibleEnding, longTermPrepaidEnding);
        BigDecimal totalAssetsOpening = AmountUtils.add(currentAssetsOpening, nonCurrentAssetsOpening);
        BigDecimal totalAssetsEnding = AmountUtils.add(currentAssetsEnding, nonCurrentAssetsEnding);

        report.getAssets().add(balanceLine("MONETARY_FUNDS", "货币资金", 2,
                monetaryOpening, monetaryEnding));
        report.getAssets().add(balanceLine("ACCOUNTS_RECEIVABLE", "应收账款", 2,
                receivableOpening, receivableEnding));
        report.getAssets().add(balanceLine("PREPAYMENTS", "预付账款", 2,
                prepaymentOpening, prepaymentEnding));
        report.getAssets().add(balanceLine("OTHER_RECEIVABLES", "其他应收款", 2,
                otherReceivableOpening, otherReceivableEnding));
        report.getAssets().add(balanceLine("INVENTORY", "存货", 2, inventoryOpening, inventoryEnding));
        report.getAssets().add(balanceLine("TOTAL_CURRENT_ASSETS", "流动资产合计", 1,
                currentAssetsOpening, currentAssetsEnding));
        report.getAssets().add(balanceLine("FIXED_ASSETS", "固定资产", 2,
                fixedAssetsOpening, fixedAssetsEnding));
        report.getAssets().add(balanceLine("CONSTRUCTION_IN_PROGRESS", "在建工程", 2,
                constructionOpening, constructionEnding));
        report.getAssets().add(balanceLine("INTANGIBLE_ASSETS", "无形资产", 2,
                intangibleOpening, intangibleEnding));
        report.getAssets().add(balanceLine("LONG_TERM_PREPAID", "长期待摊费用", 2,
                longTermPrepaidOpening, longTermPrepaidEnding));
        report.getAssets().add(balanceLine("TOTAL_NON_CURRENT_ASSETS", "非流动资产合计", 1,
                nonCurrentAssetsOpening, nonCurrentAssetsEnding));
        report.getAssets().add(balanceLine("TOTAL_ASSETS", "资产总计", 1,
                totalAssetsOpening, totalAssetsEnding));

        BigDecimal shortTermLoanOpening = sumMapped(openingNets, minus("2001"));
        BigDecimal shortTermLoanEnding = sumMapped(endingNets, minus("2001"));
        BigDecimal notePayableOpening = sumMapped(openingNets, minus("2201"));
        BigDecimal notePayableEnding = sumMapped(endingNets, minus("2201"));
        BigDecimal accountPayableOpening = sumMapped(openingNets, minus("2202"));
        BigDecimal accountPayableEnding = sumMapped(endingNets, minus("2202"));
        BigDecimal advanceOpening = sumMapped(openingNets, minus("2203"));
        BigDecimal advanceEnding = sumMapped(endingNets, minus("2203"));
        BigDecimal payrollOpening = sumMapped(openingNets, minus("2211"));
        BigDecimal payrollEnding = sumMapped(endingNets, minus("2211"));
        BigDecimal taxOpening = sumMapped(openingNets, minus("2221"));
        BigDecimal taxEnding = sumMapped(endingNets, minus("2221"));
        BigDecimal otherPayableOpening = sumMapped(openingNets, minus("2241"));
        BigDecimal otherPayableEnding = sumMapped(endingNets, minus("2241"));
        BigDecimal currentLiabilitiesOpening = sum(shortTermLoanOpening, notePayableOpening,
                accountPayableOpening, advanceOpening, payrollOpening, taxOpening, otherPayableOpening);
        BigDecimal currentLiabilitiesEnding = sum(shortTermLoanEnding, notePayableEnding,
                accountPayableEnding, advanceEnding, payrollEnding, taxEnding, otherPayableEnding);
        BigDecimal longTermLoanOpening = sumMapped(openingNets, minus("2501"));
        BigDecimal longTermLoanEnding = sumMapped(endingNets, minus("2501"));
        BigDecimal totalLiabilitiesOpening = AmountUtils.add(currentLiabilitiesOpening, longTermLoanOpening);
        BigDecimal totalLiabilitiesEnding = AmountUtils.add(currentLiabilitiesEnding, longTermLoanEnding);

        report.getLiabilities().add(balanceLine("SHORT_TERM_LOANS", "短期借款", 2,
                shortTermLoanOpening, shortTermLoanEnding));
        report.getLiabilities().add(balanceLine("NOTES_PAYABLE", "应付票据", 2,
                notePayableOpening, notePayableEnding));
        report.getLiabilities().add(balanceLine("ACCOUNTS_PAYABLE", "应付账款", 2,
                accountPayableOpening, accountPayableEnding));
        report.getLiabilities().add(balanceLine("ADVANCES_RECEIVED", "预收账款", 2,
                advanceOpening, advanceEnding));
        report.getLiabilities().add(balanceLine("PAYROLL_PAYABLE", "应付职工薪酬", 2,
                payrollOpening, payrollEnding));
        report.getLiabilities().add(balanceLine("TAXES_PAYABLE", "应交税费", 2,
                taxOpening, taxEnding));
        report.getLiabilities().add(balanceLine("OTHER_PAYABLES", "其他应付款", 2,
                otherPayableOpening, otherPayableEnding));
        report.getLiabilities().add(balanceLine("TOTAL_CURRENT_LIABILITIES", "流动负债合计", 1,
                currentLiabilitiesOpening, currentLiabilitiesEnding));
        report.getLiabilities().add(balanceLine("LONG_TERM_LOANS", "长期借款", 2,
                longTermLoanOpening, longTermLoanEnding));
        report.getLiabilities().add(balanceLine("TOTAL_NON_CURRENT_LIABILITIES", "非流动负债合计", 1,
                longTermLoanOpening, longTermLoanEnding));
        report.getLiabilities().add(balanceLine("TOTAL_LIABILITIES", "负债合计", 1,
                totalLiabilitiesOpening, totalLiabilitiesEnding));

        BigDecimal paidInCapitalOpening = sumMapped(openingNets, minus("4001"));
        BigDecimal paidInCapitalEnding = sumMapped(endingNets, minus("4001"));
        BigDecimal capitalReserveOpening = sumMapped(openingNets, minus("4002"));
        BigDecimal capitalReserveEnding = sumMapped(endingNets, minus("4002"));
        BigDecimal surplusReserveOpening = sumMapped(openingNets, minus("4101"));
        BigDecimal surplusReserveEnding = sumMapped(endingNets, minus("4101"));
        BigDecimal undistributedOpening = sumMapped(openingNets, minus("4103"), minus("4104"));
        BigDecimal undistributedEnding = AmountUtils.add(
                sumMapped(carryExcludedNets, minus("4103"), minus("4104")), ytdProfit);
        BigDecimal totalEquityOpening = sum(paidInCapitalOpening, capitalReserveOpening,
                surplusReserveOpening, undistributedOpening);
        BigDecimal totalEquityEnding = sum(paidInCapitalEnding, capitalReserveEnding,
                surplusReserveEnding, undistributedEnding);
        BigDecimal liabilitiesEquityOpening = AmountUtils.add(totalLiabilitiesOpening, totalEquityOpening);
        BigDecimal liabilitiesEquityEnding = AmountUtils.add(totalLiabilitiesEnding, totalEquityEnding);

        report.getEquity().add(balanceLine("PAID_IN_CAPITAL", "实收资本", 2,
                paidInCapitalOpening, paidInCapitalEnding));
        report.getEquity().add(balanceLine("CAPITAL_RESERVE", "资本公积", 2,
                capitalReserveOpening, capitalReserveEnding));
        report.getEquity().add(balanceLine("SURPLUS_RESERVE", "盈余公积", 2,
                surplusReserveOpening, surplusReserveEnding));
        report.getEquity().add(balanceLine("UNDISTRIBUTED_PROFIT", "未分配利润", 2,
                undistributedOpening, undistributedEnding));
        report.getEquity().add(balanceLine("TOTAL_EQUITY", "所有者权益合计", 1,
                totalEquityOpening, totalEquityEnding));
        report.getEquity().add(balanceLine("TOTAL_LIABILITIES_EQUITY", "负债和所有者权益总计", 1,
                liabilitiesEquityOpening, liabilitiesEquityEnding));

        report.setOpeningBalanced(AmountUtils.equals(totalAssetsOpening, liabilitiesEquityOpening));
        report.setEndingBalanced(AmountUtils.equals(totalAssetsEnding, liabilitiesEquityEnding));
        return report;
    }

    @Override
    public IncomeStatementReport incomeStatement(Long periodId)
    {
        GlPeriod period = requirePeriod(periodId);
        Integer fiscalYear = period.getFiscalYear();
        Integer periodNo = period.getPeriodNo();
        // 损益发生额取明细账并排除结转凭证：结转后余额表里的损益发生额已被清零
        Map<String, BigDecimal[]> current = new HashMap<>();
        Map<String, BigDecimal[]> year = new HashMap<>();
        for (Map<String, Object> row : ledgerMapper.sumPostedBySubject(fiscalYear, null, periodId,
                FinanceConstants.SOURCE_TYPE_CLOSE_CARRY))
        {
            accumulatePosted(current, row);
        }
        for (Map<String, Object> row : ledgerMapper.sumPostedBySubject(fiscalYear, periodNo, null,
                FinanceConstants.SOURCE_TYPE_CLOSE_CARRY))
        {
            accumulatePosted(year, row);
        }

        IncomeStatementReport report = new IncomeStatementReport();
        report.setPeriodId(periodId);
        report.setPeriodName(PeriodUtils.label(period));
        report.setFiscalYear(fiscalYear);
        report.setCurrencyCode(FinanceConstants.CURRENCY_CNY);

        BigDecimal revenueCurrent = incomeOf(current, plus("6001"), plus("6051"));
        BigDecimal revenueYear = incomeOf(year, plus("6001"), plus("6051"));
        BigDecimal costCurrent = expenseOf(current, plus("6401"), plus("6402"));
        BigDecimal costYear = expenseOf(year, plus("6401"), plus("6402"));
        BigDecimal taxSurchargeCurrent = expenseOf(current, plus("6403"));
        BigDecimal taxSurchargeYear = expenseOf(year, plus("6403"));
        BigDecimal sellingCurrent = expenseOf(current, plus("6601"));
        BigDecimal sellingYear = expenseOf(year, plus("6601"));
        BigDecimal adminCurrent = expenseOf(current, plus("6602"));
        BigDecimal adminYear = expenseOf(year, plus("6602"));
        BigDecimal rdCurrent = expenseOf(current, plus("6604"));
        BigDecimal rdYear = expenseOf(year, plus("6604"));
        BigDecimal financeCurrent = expenseOf(current, plus("6603"));
        BigDecimal financeYear = expenseOf(year, plus("6603"));
        BigDecimal investmentCurrent = incomeOf(current, plus("6111"));
        BigDecimal investmentYear = incomeOf(year, plus("6111"));
        BigDecimal impairmentCurrent = expenseOf(current, plus("6701"));
        BigDecimal impairmentYear = expenseOf(year, plus("6701"));
        BigDecimal operatingCurrent = sum(revenueCurrent, investmentCurrent,
                costCurrent.negate(), taxSurchargeCurrent.negate(), sellingCurrent.negate(),
                adminCurrent.negate(), rdCurrent.negate(), financeCurrent.negate(),
                impairmentCurrent.negate());
        BigDecimal operatingYear = sum(revenueYear, investmentYear,
                costYear.negate(), taxSurchargeYear.negate(), sellingYear.negate(),
                adminYear.negate(), rdYear.negate(), financeYear.negate(),
                impairmentYear.negate());
        BigDecimal nonOperatingIncomeCurrent = incomeOf(current, plus("6301"));
        BigDecimal nonOperatingIncomeYear = incomeOf(year, plus("6301"));
        BigDecimal nonOperatingExpenseCurrent = expenseOf(current, plus("6711"));
        BigDecimal nonOperatingExpenseYear = expenseOf(year, plus("6711"));
        BigDecimal totalProfitCurrent = sum(operatingCurrent, nonOperatingIncomeCurrent,
                nonOperatingExpenseCurrent.negate());
        BigDecimal totalProfitYear = sum(operatingYear, nonOperatingIncomeYear,
                nonOperatingExpenseYear.negate());
        BigDecimal incomeTaxCurrent = expenseOf(current, plus("6801"));
        BigDecimal incomeTaxYear = expenseOf(year, plus("6801"));
        BigDecimal netProfitCurrent = sum(totalProfitCurrent, incomeTaxCurrent.negate());
        BigDecimal netProfitYear = sum(totalProfitYear, incomeTaxYear.negate());

        report.getRows().add(incomeLine("REVENUE", "一、营业收入", 1, revenueCurrent, revenueYear));
        report.getRows().add(incomeLine("COST", "减：营业成本", 2, costCurrent, costYear));
        report.getRows().add(incomeLine("TAX_SURCHARGE", "税金及附加", 2,
                taxSurchargeCurrent, taxSurchargeYear));
        report.getRows().add(incomeLine("SELLING_EXPENSE", "销售费用", 2, sellingCurrent, sellingYear));
        report.getRows().add(incomeLine("ADMIN_EXPENSE", "管理费用", 2, adminCurrent, adminYear));
        report.getRows().add(incomeLine("RD_EXPENSE", "研发费用", 2, rdCurrent, rdYear));
        report.getRows().add(incomeLine("FINANCE_EXPENSE", "财务费用", 2, financeCurrent, financeYear));
        report.getRows().add(incomeLine("INVESTMENT_INCOME", "加：投资收益", 2,
                investmentCurrent, investmentYear));
        report.getRows().add(incomeLine("ASSET_IMPAIRMENT", "减：资产减值损失", 2,
                impairmentCurrent, impairmentYear));
        report.getRows().add(incomeLine("OPERATING_PROFIT", "二、营业利润", 1,
                operatingCurrent, operatingYear));
        report.getRows().add(incomeLine("NON_OPERATING_INCOME", "加：营业外收入", 2,
                nonOperatingIncomeCurrent, nonOperatingIncomeYear));
        report.getRows().add(incomeLine("NON_OPERATING_EXPENSE", "减：营业外支出", 2,
                nonOperatingExpenseCurrent, nonOperatingExpenseYear));
        report.getRows().add(incomeLine("TOTAL_PROFIT", "三、利润总额", 1,
                totalProfitCurrent, totalProfitYear));
        report.getRows().add(incomeLine("INCOME_TAX", "减：所得税费用", 2,
                incomeTaxCurrent, incomeTaxYear));
        report.getRows().add(incomeLine("NET_PROFIT", "四、净利润", 1,
                netProfitCurrent, netProfitYear));
        return report;
    }

    @Override
    public CashFlowReport cashFlow(Long periodId)
    {
        GlPeriod period = requirePeriod(periodId);
        CashFlowReport report = new CashFlowReport();
        report.setPeriodId(periodId);
        report.setPeriodName(PeriodUtils.label(period));
        report.setFiscalYear(period.getFiscalYear());
        report.setCurrencyCode(FinanceConstants.CURRENCY_CNY);
        report.setCurrent(buildCashFlowSection(ledgerMapper.selectCashFlowTotals(
                period.getFiscalYear(), null, periodId)));
        report.setYearToDate(buildCashFlowSection(ledgerMapper.selectCashFlowTotals(
                period.getFiscalYear(), period.getPeriodNo(), null)));
        return report;
    }

    private static CashFlowReport.Section buildCashFlowSection(List<Map<String, Object>> totals)
    {
        CashFlowReport.Section section = new CashFlowReport.Section();
        for (Map<String, Object> total : totals)
        {
            String category = toText(total.get("cashFlowCategory"));
            String direction = toText(total.get("direction"));
            boolean inflow = FLOW_INFLOW.equals(direction);
            BigDecimal debit = toDecimal(total.get("localDebit"));
            BigDecimal credit = toDecimal(total.get("localCredit"));
            BigDecimal amount = AmountUtils.scale(inflow
                    ? debit.subtract(credit) : credit.subtract(debit));
            CashFlowReport.Item item = new CashFlowReport.Item();
            item.setItemCode(toText(total.get("itemCode")));
            item.setItemName(toText(total.get("itemName")));
            item.setCashFlowCategory(category);
            item.setDirection(direction);
            item.setAmount(amount);
            section.getItems().add(item);
            if (FLOW_OPERATING.equals(category))
            {
                if (inflow)
                {
                    section.setOperatingInflow(AmountUtils.add(section.getOperatingInflow(), amount));
                }
                else
                {
                    section.setOperatingOutflow(AmountUtils.add(section.getOperatingOutflow(), amount));
                }
            }
            else if (FLOW_INVESTING.equals(category))
            {
                if (inflow)
                {
                    section.setInvestingInflow(AmountUtils.add(section.getInvestingInflow(), amount));
                }
                else
                {
                    section.setInvestingOutflow(AmountUtils.add(section.getInvestingOutflow(), amount));
                }
            }
            else if (FLOW_FINANCING.equals(category))
            {
                if (inflow)
                {
                    section.setFinancingInflow(AmountUtils.add(section.getFinancingInflow(), amount));
                }
                else
                {
                    section.setFinancingOutflow(AmountUtils.add(section.getFinancingOutflow(), amount));
                }
            }
        }
        section.setOperatingNet(AmountUtils.subtract(
                section.getOperatingInflow(), section.getOperatingOutflow()));
        section.setInvestingNet(AmountUtils.subtract(
                section.getInvestingInflow(), section.getInvestingOutflow()));
        section.setFinancingNet(AmountUtils.subtract(
                section.getFinancingInflow(), section.getFinancingOutflow()));
        section.setNetIncrease(sum(section.getOperatingNet(),
                section.getInvestingNet(), section.getFinancingNet()));
        return section;
    }

    /** 科目余额净额（借正贷负）按模板码求和；模板码命中自身及其点号子科目 */
    private static BigDecimal sumMapped(Map<String, BigDecimal> nets, Sign... signs)
    {
        BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<String, BigDecimal> entry : nets.entrySet())
        {
            for (Sign sign : signs)
            {
                if (matchesCode(entry.getKey(), sign.code()))
                {
                    total = AmountUtils.add(total, sign.sign() > 0
                            ? entry.getValue() : entry.getValue().negate());
                }
            }
        }
        return AmountUtils.scale(total);
    }

    /** 收益类行：贷减借（红字冲销为负），再按模板符号叠加 */
    private static BigDecimal incomeOf(Map<String, BigDecimal[]> sums, Sign... signs)
    {
        BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<String, BigDecimal[]> entry : sums.entrySet())
        {
            for (Sign sign : signs)
            {
                if (matchesCode(entry.getKey(), sign.code()))
                {
                    BigDecimal amount = AmountUtils.subtract(
                            entry.getValue()[1], entry.getValue()[0]);
                    total = AmountUtils.add(total, sign.sign() > 0 ? amount : amount.negate());
                }
            }
        }
        return AmountUtils.scale(total);
    }

    /** 成本费用类行：借减贷（红字冲销为负），再按模板符号叠加 */
    private static BigDecimal expenseOf(Map<String, BigDecimal[]> sums, Sign... signs)
    {
        BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<String, BigDecimal[]> entry : sums.entrySet())
        {
            for (Sign sign : signs)
            {
                if (matchesCode(entry.getKey(), sign.code()))
                {
                    BigDecimal amount = AmountUtils.subtract(
                            entry.getValue()[0], entry.getValue()[1]);
                    total = AmountUtils.add(total, sign.sign() > 0 ? amount : amount.negate());
                }
            }
        }
        return AmountUtils.scale(total);
    }

    private static boolean matchesCode(String subjectCode, String templateCode)
    {
        return subjectCode != null
                && (subjectCode.equals(templateCode) || subjectCode.startsWith(templateCode + "."));
    }

    private static void accumulate(Map<String, BigDecimal> nets, String subjectCode, BigDecimal amount)
    {
        if (subjectCode == null)
        {
            return;
        }
        nets.merge(subjectCode, amount, AmountUtils::add);
    }

    private static void accumulatePosted(Map<String, BigDecimal[]> sums, Map<String, Object> row)
    {
        String subjectCode = toText(row.get("subjectCode"));
        if (subjectCode == null)
        {
            return;
        }
        BigDecimal[] pair = sums.computeIfAbsent(subjectCode,
                code -> new BigDecimal[] {BigDecimal.ZERO, BigDecimal.ZERO});
        pair[0] = AmountUtils.add(pair[0], toDecimal(row.get("localDebit")));
        pair[1] = AmountUtils.add(pair[1], toDecimal(row.get("localCredit")));
    }

    private static BigDecimal sum(BigDecimal... values)
    {
        BigDecimal total = BigDecimal.ZERO;
        for (BigDecimal value : values)
        {
            total = AmountUtils.add(total, value);
        }
        return total;
    }

    private static BalanceSheetReport.Line balanceLine(String code, String label, int level,
            BigDecimal opening, BigDecimal ending)
    {
        BalanceSheetReport.Line line = new BalanceSheetReport.Line();
        line.setCode(code);
        line.setLabel(label);
        line.setLevel(level);
        line.setOpeningAmount(AmountUtils.scale(opening));
        line.setEndingAmount(AmountUtils.scale(ending));
        return line;
    }

    private static IncomeStatementReport.Line incomeLine(String code, String label, int level,
            BigDecimal current, BigDecimal year)
    {
        IncomeStatementReport.Line line = new IncomeStatementReport.Line();
        line.setCode(code);
        line.setLabel(label);
        line.setLevel(level);
        line.setCurrentAmount(AmountUtils.scale(current));
        line.setYearAmount(AmountUtils.scale(year));
        return line;
    }

    private static BigDecimal toDecimal(Object value)
    {
        if (value == null)
        {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal decimal)
        {
            return decimal;
        }
        return new BigDecimal(value.toString());
    }

    private static String toText(Object value)
    {
        return value == null ? null : value.toString();
    }

    private record Sign(String code, int sign)
    {
    }

    private static Sign plus(String code)
    {
        return new Sign(code, 1);
    }

    private static Sign minus(String code)
    {
        return new Sign(code, -1);
    }
}
