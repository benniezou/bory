package com.bory.fms.service.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FmsConstants;
import com.bory.fms.domain.FmGlBalance;
import com.bory.fms.domain.FmGlLedger;
import com.bory.fms.domain.FmGlPeriod;
import com.bory.fms.mapper.FmGlBalanceMapper;
import com.bory.fms.mapper.FmGlLedgerMapper;
import com.bory.fms.mapper.FmGlPeriodMapper;
import com.bory.fms.service.IFmBalanceService;
import com.bory.fms.service.IFmSubjectService;
import com.bory.fms.support.AmountUtils;
import com.bory.fms.support.FmsAuditSupport;
import com.bory.fms.support.FmsPeriodUtils;
import com.bory.fms.support.SubjectTreeUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FmBalanceServiceImpl implements IFmBalanceService
{
    private final FmGlBalanceMapper balanceMapper;
    private final FmGlLedgerMapper ledgerMapper;
    private final FmGlPeriodMapper periodMapper;
    private final IFmSubjectService subjectService;
    private final VoucherPostingSupport postingSupport;

    public FmBalanceServiceImpl(FmGlBalanceMapper balanceMapper, FmGlLedgerMapper ledgerMapper,
            FmGlPeriodMapper periodMapper, IFmSubjectService subjectService,
            VoucherPostingSupport postingSupport)
    {
        this.balanceMapper = balanceMapper;
        this.ledgerMapper = ledgerMapper;
        this.periodMapper = periodMapper;
        this.subjectService = subjectService;
        this.postingSupport = postingSupport;
    }

    @Override
    public List<FmGlBalance> selectView(Long periodId, Long subjectId, String currencyCode, boolean onlyNonZero)
    {
        List<Long> subjectIds = SubjectTreeUtils.selfAndDescendantIds(
                subjectService.selectAll(false), subjectId);
        List<FmGlBalance> rows = balanceMapper.selectViewByPeriod(periodId, subjectIds, currencyCode);
        if (!onlyNonZero)
        {
            return rows;
        }
        List<FmGlBalance> filtered = new ArrayList<>();
        for (FmGlBalance row : rows)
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
        FmGlPeriod period = postingSupport.lockOpenPeriod(periodId);
        ensureNoLaterPostings(period);

        Map<BalanceKey, BigDecimal[]> totals = new TreeMap<>(
                java.util.Comparator.comparing(BalanceKey::subjectId)
                        .thenComparing(BalanceKey::currencyCode));
        for (Map<String, Object> row : ledgerMapper.aggregateBySubjectCurrency(periodId))
        {
            Long subjectId = toLong(row.get("subjectId"));
            String currency = row.get("currencyCode") == null ? FmsConstants.CURRENCY_CNY
                    : row.get("currencyCode").toString();
            BigDecimal debit = AmountUtils.scale(toDecimal(row.get("debitAmount")));
            BigDecimal credit = AmountUtils.scale(toDecimal(row.get("creditAmount")));
            BigDecimal localDebit = AmountUtils.scale(toDecimal(row.get("localDebitAmount")));
            BigDecimal localCredit = AmountUtils.scale(toDecimal(row.get("localCreditAmount")));
            if (FmsConstants.CURRENCY_CNY.equals(currency))
            {
                accumulate(totals, subjectId, currency, debit, credit);
            }
            else
            {
                accumulate(totals, subjectId, currency, debit, credit);
                accumulate(totals, subjectId, FmsConstants.CURRENCY_CNY, localDebit, localCredit);
            }
        }

        balanceMapper.deleteByPeriod(periodId);
        for (Map.Entry<BalanceKey, BigDecimal[]> entry : totals.entrySet())
        {
            FmGlBalance prior = balanceMapper.selectPriorEnding(periodId,
                    entry.getKey().subjectId(), entry.getKey().currencyCode());
            FmGlBalance balance = new FmGlBalance();
            balance.setPeriodId(periodId);
            balance.setSubjectId(entry.getKey().subjectId());
            balance.setCurrencyCode(entry.getKey().currencyCode());
            balance.setOpeningDebit(prior == null ? BigDecimal.ZERO : AmountUtils.scale(prior.getEndingDebit()));
            balance.setOpeningCredit(prior == null ? BigDecimal.ZERO : AmountUtils.scale(prior.getEndingCredit()));
            balance.setPeriodDebit(AmountUtils.scale(entry.getValue()[0]));
            balance.setPeriodCredit(AmountUtils.scale(entry.getValue()[1]));
            VoucherPostingSupport.recomputeEnding(balance);
            balance.setIsDeleted(0);
            FmsAuditSupport.stampCreate(balance);
            balanceMapper.insert(balance);
        }
    }

    private void ensureNoLaterPostings(FmGlPeriod period)
    {
        List<FmGlPeriod> later = new ArrayList<>(periodMapper.selectList(
                new LambdaQueryWrapper<FmGlPeriod>()
                        .eq(FmGlPeriod::getFiscalYear, period.getFiscalYear())
                        .gt(FmGlPeriod::getPeriodNo, period.getPeriodNo())));
        later.addAll(periodMapper.selectList(new LambdaQueryWrapper<FmGlPeriod>()
                .gt(FmGlPeriod::getFiscalYear, period.getFiscalYear())));
        if (later.isEmpty())
        {
            return;
        }
        List<Long> laterIds = later.stream().map(FmGlPeriod::getId).toList();
        Long posted = ledgerMapper.selectCount(new LambdaQueryWrapper<FmGlLedger>()
                .in(FmGlLedger::getPeriodId, laterIds));
        if (posted != null && posted > 0)
        {
            throw new ServiceException(String.format(
                    "期间 %s 之后的期间已有过账数据，重算会破坏后续期间的期初，禁止重算",
                    FmsPeriodUtils.label(period)));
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
