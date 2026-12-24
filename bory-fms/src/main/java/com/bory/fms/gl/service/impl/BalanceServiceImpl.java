package com.bory.fms.gl.service.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FinanceConstants;
import com.bory.fms.gl.domain.GlBalance;
import com.bory.fms.gl.domain.GlLedger;
import com.bory.fms.gl.domain.GlPeriod;
import com.bory.fms.gl.mapper.GlBalanceMapper;
import com.bory.fms.gl.mapper.GlLedgerMapper;
import com.bory.fms.gl.mapper.GlPeriodMapper;
import com.bory.fms.gl.service.IBalanceService;
import com.bory.fms.gl.service.ISubjectService;
import com.bory.fms.support.AmountUtils;
import com.bory.fms.support.AuditSupport;
import com.bory.fms.support.PeriodUtils;
import com.bory.fms.gl.support.SubjectTreeUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bory.fms.gl.support.VoucherPostingSupport;
@Service
public class BalanceServiceImpl implements IBalanceService
{
    private final GlBalanceMapper balanceMapper;
    private final GlLedgerMapper ledgerMapper;
    private final GlPeriodMapper periodMapper;
    private final ISubjectService subjectService;
    private final VoucherPostingSupport postingSupport;

    public BalanceServiceImpl(GlBalanceMapper balanceMapper, GlLedgerMapper ledgerMapper,
            GlPeriodMapper periodMapper, ISubjectService subjectService,
            VoucherPostingSupport postingSupport)
    {
        this.balanceMapper = balanceMapper;
        this.ledgerMapper = ledgerMapper;
        this.periodMapper = periodMapper;
        this.subjectService = subjectService;
        this.postingSupport = postingSupport;
    }

    @Override
    public List<GlBalance> selectView(Long periodId, Long subjectId, String currencyCode, boolean onlyNonZero)
    {
        List<Long> subjectIds = SubjectTreeUtils.selfAndDescendantIds(
                subjectService.selectAll(false), subjectId);
        List<GlBalance> rows = balanceMapper.selectViewByPeriod(periodId, subjectIds, currencyCode);
        if (!onlyNonZero)
        {
            return rows;
        }
        List<GlBalance> filtered = new ArrayList<>();
        for (GlBalance row : rows)
        {
            if (AmountUtils.nvl(row.getOpeningDebit()).signum() != 0
                    || AmountUtils.nvl(row.getOpeningCredit()).signum() != 0
                    || AmountUtils.nvl(row.getPeriodDebit()).signum() != 0
                    || AmountUtils.nvl(row.getPeriodCredit()).signum() != 0
                    || AmountUtils.nvl(row.getEndingDebit()).signum() != 0
                    || AmountUtils.nvl(row.getEndingCredit()).signum() != 0)
            {
                filtered.add(row);
            }
        }
        return filtered;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void recalc(Long periodId)
    {
        GlPeriod period = postingSupport.lockOpenPeriod(periodId);
        ensureNoLaterPostings(period);

        Map<BalanceKey, BigDecimal[]> totals = new TreeMap<>(
                java.util.Comparator.comparing(BalanceKey::subjectId)
                        .thenComparing(BalanceKey::currencyCode));
        for (Map<String, Object> row : ledgerMapper.aggregateBySubjectCurrency(periodId))
        {
            Long subjectId = toLong(row.get("subjectId"));
            String currency = row.get("currencyCode") == null ? FinanceConstants.CURRENCY_CNY
                    : row.get("currencyCode").toString();
            BigDecimal debit = AmountUtils.scale(toDecimal(row.get("debitAmount")));
            BigDecimal credit = AmountUtils.scale(toDecimal(row.get("creditAmount")));
            BigDecimal localDebit = AmountUtils.scale(toDecimal(row.get("localDebitAmount")));
            BigDecimal localCredit = AmountUtils.scale(toDecimal(row.get("localCreditAmount")));
            if (FinanceConstants.CURRENCY_CNY.equals(currency))
            {
                accumulate(totals, subjectId, currency, debit, credit);
            }
            else
            {
                accumulate(totals, subjectId, currency, debit, credit);
                accumulate(totals, subjectId, FinanceConstants.CURRENCY_CNY, localDebit, localCredit);
            }
        }

        balanceMapper.deleteByPeriod(periodId);
        for (Map.Entry<BalanceKey, BigDecimal[]> entry : totals.entrySet())
        {
            GlBalance prior = balanceMapper.selectPriorEnding(periodId,
                    entry.getKey().subjectId(), entry.getKey().currencyCode());
            GlBalance balance = new GlBalance();
            balance.setPeriodId(periodId);
            balance.setSubjectId(entry.getKey().subjectId());
            balance.setCurrencyCode(entry.getKey().currencyCode());
            balance.setOpeningDebit(prior == null ? BigDecimal.ZERO : AmountUtils.scale(prior.getEndingDebit()));
            balance.setOpeningCredit(prior == null ? BigDecimal.ZERO : AmountUtils.scale(prior.getEndingCredit()));
            balance.setPeriodDebit(AmountUtils.scale(entry.getValue()[0]));
            balance.setPeriodCredit(AmountUtils.scale(entry.getValue()[1]));
            VoucherPostingSupport.recomputeEnding(balance);
            balance.setIsDeleted(0);
            AuditSupport.stampCreate(balance);
            balanceMapper.insert(balance);
        }
    }

    private void ensureNoLaterPostings(GlPeriod period)
    {
        List<GlPeriod> later = new ArrayList<>(periodMapper.selectList(
                new LambdaQueryWrapper<GlPeriod>()
                        .eq(GlPeriod::getFiscalYear, period.getFiscalYear())
                        .gt(GlPeriod::getPeriodNo, period.getPeriodNo())));
        later.addAll(periodMapper.selectList(new LambdaQueryWrapper<GlPeriod>()
                .gt(GlPeriod::getFiscalYear, period.getFiscalYear())));
        if (later.isEmpty())
        {
            return;
        }
        List<Long> laterIds = later.stream().map(GlPeriod::getId).toList();
        Long posted = ledgerMapper.selectCount(new LambdaQueryWrapper<GlLedger>()
                .in(GlLedger::getPeriodId, laterIds));
        if (posted != null && posted > 0)
        {
            throw new ServiceException(String.format(
                    "期间 %s 之后的期间已有过账数据，重算会破坏后续期间的期初，禁止重算",
                    PeriodUtils.label(period)));
        }
    }

    private void accumulate(Map<BalanceKey, BigDecimal[]> totals, Long subjectId, String currency,
            BigDecimal debit, BigDecimal credit)
    {
        BigDecimal[] amounts = totals.computeIfAbsent(new BalanceKey(subjectId, currency),
                key -> new BigDecimal[] { BigDecimal.ZERO, BigDecimal.ZERO });
        amounts[0] = amounts[0].add(AmountUtils.nvl(debit));
        amounts[1] = amounts[1].add(AmountUtils.nvl(credit));
    }

    private BigDecimal toDecimal(Object value)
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

    private Long toLong(Object value)
    {
        if (value == null)
        {
            return null;
        }
        if (value instanceof Number number)
        {
            return number.longValue();
        }
        return Long.valueOf(value.toString());
    }

    private record BalanceKey(Long subjectId, String currencyCode)
    {
    }
}
