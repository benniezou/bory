package com.bory.fms.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FmsConstants;
import com.bory.fms.domain.FmGlBalance;
import com.bory.fms.domain.FmGlLedger;
import com.bory.fms.domain.FmGlPeriod;
import com.bory.fms.domain.FmGlVoucher;
import com.bory.fms.domain.FmGlVoucherLine;
import com.bory.fms.mapper.FmGlBalanceMapper;
import com.bory.fms.mapper.FmGlLedgerMapper;
import com.bory.fms.mapper.FmGlPeriodMapper;
import com.bory.fms.mapper.FmGlVoucherMapper;
import com.bory.fms.support.AmountUtils;
import com.bory.fms.support.FmsAuditSupport;
import com.bory.fms.support.FmsPeriodUtils;
import org.springframework.stereotype.Component;

/**
 * 过账引擎：REVIEWED → POSTED，写明细账 + 更新期间余额。
 * <p>
 * 调用方必须已锁定期间行（{@link FmGlPeriodMapper#selectForUpdate}），
 * 同一期间的余额写入由此串行化；这里再从「更早期间必须已结账」上保证
 * 新建余额行的期初取自已封账的最近期末，不会随后续记账漂移。
 */
@Component
public class VoucherPostingSupport
{
    private final FmGlVoucherMapper voucherMapper;
    private final FmGlLedgerMapper ledgerMapper;
    private final FmGlBalanceMapper balanceMapper;
    private final FmGlPeriodMapper periodMapper;

    public VoucherPostingSupport(FmGlVoucherMapper voucherMapper, FmGlLedgerMapper ledgerMapper,
            FmGlBalanceMapper balanceMapper, FmGlPeriodMapper periodMapper)
    {
        this.voucherMapper = voucherMapper;
        this.ledgerMapper = ledgerMapper;
        this.balanceMapper = balanceMapper;
        this.periodMapper = periodMapper;
    }

    /** 锁定期间并要求可记账：期间存在且状态为 OPEN */
    public FmGlPeriod lockOpenPeriod(Long periodId)
    {
        FmGlPeriod period = periodMapper.selectForUpdate(periodId);
        if (period == null)
        {
            throw new ServiceException("会计期间不存在");
        }
        if (!FmsConstants.PERIOD_OPEN.equals(period.getPeriodStatus()))
        {
            throw new ServiceException(String.format("会计期间 %s 当前状态为 %s，不允许记账",
                    FmsPeriodUtils.label(period), period.getPeriodStatus()));
        }
        return period;
    }

    /**
     * 更早期间必须已结账：余额期初取最近一期期末，若该期还能继续记账，
     * 期初就会在后续过账后失真。跨年时只检查上一年 12 月（存在才检查）。
     */
    public void ensurePriorPeriodsClosed(FmGlPeriod period)
    {
        List<FmGlPeriod> earlier = periodMapper.selectList(new LambdaQueryWrapper<FmGlPeriod>()
                .eq(FmGlPeriod::getFiscalYear, period.getFiscalYear())
                .lt(FmGlPeriod::getPeriodNo, period.getPeriodNo())
                .orderByAsc(FmGlPeriod::getPeriodNo));
        for (FmGlPeriod candidate : earlier)
        {
            if (!FmsConstants.PERIOD_CLOSED.equals(candidate.getPeriodStatus()))
            {
                throw new ServiceException(String.format(
                        "期间 %s 尚未结账，不能在其后期间记账；请先完成以前期间结账",
                        FmsPeriodUtils.label(candidate)));
            }
        }
        if (period.getPeriodNo() != null && period.getPeriodNo() == 1)
        {
            FmGlPeriod december = periodMapper.selectOne(new LambdaQueryWrapper<FmGlPeriod>()
                    .eq(FmGlPeriod::getFiscalYear, period.getFiscalYear() - 1)
                    .eq(FmGlPeriod::getPeriodNo, 12)
                    .last("LIMIT 1"));
            if (december != null && !FmsConstants.PERIOD_CLOSED.equals(december.getPeriodStatus()))
            {
                throw new ServiceException(String.format("上一年度期间 %s 尚未结账，不能在新年度记账",
                        FmsPeriodUtils.label(december)));
            }
        }
    }

    /**
     * 核销期间门禁（BORY-12-0340）：按业务日期解析所属会计期间，期间已 CLOSED 即拒绝回改子账。
     * 结账判定复用 {@link FmsConstants#PERIOD_CLOSED}，与过账侧保持一致；期间未建立时不阻断
     * （核销不写 GL，只防已关账期间被子账回改）。
     */
    public void ensurePeriodNotClosed(LocalDate date, String action)
    {
        if (date == null)
        {
            return;
        }
        FmGlPeriod period = periodMapper.selectOne(new LambdaQueryWrapper<FmGlPeriod>()
                .le(FmGlPeriod::getStartDate, date)
                .ge(FmGlPeriod::getEndDate, date)
                .last("LIMIT 1"));
        if (period != null && FmsConstants.PERIOD_CLOSED.equals(period.getPeriodStatus()))
        {
            throw new ServiceException(String.format("会计期间 %s 已结账，不允许%s",
                    FmsPeriodUtils.label(period), action));
        }
    }

    /**
     * 执行过账：CAS 状态、写明细账、累计余额。调用方持有期间行锁。
     */
    public void post(FmGlVoucher voucher, List<FmGlVoucherLine> lines)
    {
        Long operatorId = FmsAuditSupport.currentUserId();
        int updated = voucherMapper.update(null, Wrappers.<FmGlVoucher>lambdaUpdate()
                .eq(FmGlVoucher::getId, voucher.getId())
                .eq(FmGlVoucher::getStatus, FmsConstants.VOUCHER_REVIEWED)
                .set(FmGlVoucher::getStatus, FmsConstants.VOUCHER_POSTED)
                .set(FmGlVoucher::getPosterId, operatorId)
                .set(FmGlVoucher::getPostedAt, LocalDateTime.now())
                .set(FmGlVoucher::getUpdateBy, FmsAuditSupport.currentOperator())
                .set(FmGlVoucher::getUpdateByName, FmsAuditSupport.currentOperatorName()));
        if (updated == 0)
        {
            throw new ServiceException("凭证状态已被他人变更，只有已审核凭证才能过账");
        }
        voucher.setStatus(FmsConstants.VOUCHER_POSTED);

        Map<BalanceKey, BigDecimal[]> deltas = new TreeMap<>(
                Comparator.comparing(BalanceKey::subjectId).thenComparing(BalanceKey::currencyCode));
        for (FmGlVoucherLine line : lines)
        {
            Long exists = ledgerMapper.selectCount(new LambdaQueryWrapper<FmGlLedger>()
                    .eq(FmGlLedger::getVoucherLineId, line.getId()));
            if (exists != null && exists > 0)
            {
                throw new ServiceException("凭证明细已存在明细账记录，不能重复过账");
            }
            FmGlLedger ledger = new FmGlLedger();
            ledger.setVoucherLineId(line.getId());
            ledger.setVoucherId(voucher.getId());
            ledger.setPeriodId(voucher.getPeriodId());
            ledger.setSubjectId(line.getSubjectId());
            ledger.setVoucherDate(voucher.getVoucherDate());
            ledger.setCurrencyCode(line.getCurrencyCode());
            ledger.setDebitAmount(AmountUtils.scale(line.getDebitAmount()));
            ledger.setCreditAmount(AmountUtils.scale(line.getCreditAmount()));
            ledger.setLocalDebitAmount(AmountUtils.scale(line.getLocalDebitAmount()));
            ledger.setLocalCreditAmount(AmountUtils.scale(line.getLocalCreditAmount()));
            ledger.setIsDeleted(0);
            FmsAuditSupport.stampCreate(ledger);
            ledgerMapper.insert(ledger);

            // 本位币行：所有分录的本位币金额都计入 CNY 余额行
            accumulate(deltas, line.getSubjectId(), FmsConstants.CURRENCY_CNY,
                    line.getLocalDebitAmount(), line.getLocalCreditAmount());
            // 外币行：原币金额单独累计
            if (!FmsConstants.CURRENCY_CNY.equals(line.getCurrencyCode()))
            {
                accumulate(deltas, line.getSubjectId(), line.getCurrencyCode(),
                        line.getDebitAmount(), line.getCreditAmount());
            }
        }
        for (Map.Entry<BalanceKey, BigDecimal[]> entry : deltas.entrySet())
        {
            applyBalance(voucher.getPeriodId(), entry.getKey(), entry.getValue()[0], entry.getValue()[1]);
        }
    }

    private void accumulate(Map<BalanceKey, BigDecimal[]> deltas, Long subjectId, String currency,
            BigDecimal debit, BigDecimal credit)
    {
        BigDecimal[] amounts = deltas.computeIfAbsent(new BalanceKey(subjectId, currency),
                key -> new BigDecimal[] { BigDecimal.ZERO, BigDecimal.ZERO });
        amounts[0] = amounts[0].add(AmountUtils.nvl(debit));
        amounts[1] = amounts[1].add(AmountUtils.nvl(credit));
    }

    private void applyBalance(Long periodId, BalanceKey key, BigDecimal debitDelta, BigDecimal creditDelta)
    {
        FmGlBalance balance = balanceMapper.selectForUpdate(periodId, key.subjectId(), key.currencyCode());
        if (balance == null)
        {
            FmGlBalance prior = balanceMapper.selectPriorEnding(periodId, key.subjectId(), key.currencyCode());
            balance = new FmGlBalance();
            balance.setPeriodId(periodId);
            balance.setSubjectId(key.subjectId());
            balance.setCurrencyCode(key.currencyCode());
            balance.setOpeningDebit(prior == null ? BigDecimal.ZERO : AmountUtils.scale(prior.getEndingDebit()));
            balance.setOpeningCredit(prior == null ? BigDecimal.ZERO : AmountUtils.scale(prior.getEndingCredit()));
            balance.setPeriodDebit(AmountUtils.scale(debitDelta));
            balance.setPeriodCredit(AmountUtils.scale(creditDelta));
            recomputeEnding(balance);
            balance.setIsDeleted(0);
            FmsAuditSupport.stampCreate(balance);
            balanceMapper.insert(balance);
            return;
        }
        balance.setPeriodDebit(AmountUtils.scale(AmountUtils.nvl(balance.getPeriodDebit()).add(debitDelta)));
        balance.setPeriodCredit(AmountUtils.scale(AmountUtils.nvl(balance.getPeriodCredit()).add(creditDelta)));
        recomputeEnding(balance);
        FmsAuditSupport.stampUpdate(balance);
        balanceMapper.updateById(balance);
    }

    static void recomputeEnding(FmGlBalance balance)
    {
        BigDecimal net = AmountUtils.nvl(balance.getOpeningDebit())
                .subtract(AmountUtils.nvl(balance.getOpeningCredit()))
                .add(AmountUtils.nvl(balance.getPeriodDebit()))
                .subtract(AmountUtils.nvl(balance.getPeriodCredit()));
        net = AmountUtils.scale(net);
        if (net.signum() >= 0)
        {
            balance.setEndingDebit(net);
            balance.setEndingCredit(BigDecimal.ZERO);
        }
        else
        {
            balance.setEndingDebit(BigDecimal.ZERO);
            balance.setEndingCredit(net.negate());
        }
    }

    private record BalanceKey(Long subjectId, String currencyCode)
    {
    }
}
