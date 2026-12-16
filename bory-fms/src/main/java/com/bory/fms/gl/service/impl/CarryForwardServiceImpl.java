package com.bory.fms.gl.service.impl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FinanceConstants;
import com.bory.fms.gl.domain.GlBalance;
import com.bory.fms.gl.domain.GlPeriod;
import com.bory.fms.gl.domain.GlSubject;
import com.bory.fms.gl.domain.GlVoucher;
import com.bory.fms.gl.domain.GlVoucherLine;
import com.bory.fms.gl.domain.GlVoucherSource;
import com.bory.fms.gl.mapper.GlSubjectMapper;
import com.bory.fms.gl.mapper.GlVoucherLineMapper;
import com.bory.fms.gl.mapper.GlVoucherMapper;
import com.bory.fms.gl.mapper.GlVoucherSourceMapper;
import com.bory.fms.gl.service.ICarryForwardService;
import com.bory.fms.support.AmountUtils;
import com.bory.fms.gl.support.CarryForwardSupport;
import com.bory.fms.support.AuditSupport;
import com.bory.fms.support.PeriodUtils;
import com.bory.system.number.service.BusinessNumberService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bory.fms.gl.support.VoucherPostingSupport;
/**
 * 期末结转（账结法）：把本期损益类科目的期末余额逐科目结转到本年利润，生成结转凭证并直接过账。
 * <p>
 * 口径：按余额行方向反向冲平——期末借方余额贷记该科目，期末贷方余额借记该科目，
 * 本年利润按收入/成本费用两个方向各记一行，保证借贷合计相等；只处理本位币，
 * 存在外币损益余额时拒绝（结转凭证不产生外币行，外币余额会漏结）。
 * <p>
 * 幂等：结转前要求本期无草稿/已审核凭证、且不存在已过账结转凭证；来源唯一键
 * {@code FMS:CLOSE_CARRY:<期间ID>:<序号>} 兜底并发（期间行锁已串行化同期间结转）。
 * 结转凭证被红冲后原凭证转 REVERSED，可重新结转。
 */
@Service
public class CarryForwardServiceImpl implements ICarryForwardService
{
    private final GlVoucherMapper voucherMapper;
    private final GlVoucherLineMapper lineMapper;
    private final GlVoucherSourceMapper sourceMapper;
    private final GlSubjectMapper subjectMapper;
    private final CarryForwardSupport carrySupport;
    private final VoucherPostingSupport postingSupport;
    private final BusinessNumberService businessNumberService;

    public CarryForwardServiceImpl(GlVoucherMapper voucherMapper, GlVoucherLineMapper lineMapper,
            GlVoucherSourceMapper sourceMapper, GlSubjectMapper subjectMapper,
            CarryForwardSupport carrySupport, VoucherPostingSupport postingSupport,
            BusinessNumberService businessNumberService)
    {
        this.voucherMapper = voucherMapper;
        this.lineMapper = lineMapper;
        this.sourceMapper = sourceMapper;
        this.subjectMapper = subjectMapper;
        this.carrySupport = carrySupport;
        this.postingSupport = postingSupport;
        this.businessNumberService = businessNumberService;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long carryForward(Long periodId)
    {
        GlPeriod period = postingSupport.lockOpenPeriod(periodId);
        postingSupport.ensurePriorPeriodsClosed(period);
        String label = PeriodUtils.label(period);

        Long unposted = voucherMapper.selectCount(new LambdaQueryWrapper<GlVoucher>()
                .eq(GlVoucher::getPeriodId, period.getId())
                .in(GlVoucher::getStatus, FinanceConstants.VOUCHER_DRAFT, FinanceConstants.VOUCHER_REVIEWED));
        if (unposted != null && unposted > 0)
        {
            throw new ServiceException(String.format("期间 %s 仍有 %d 张草稿/已审核凭证未过账，不能结转",
                    label, unposted));
        }
        if (carrySupport.hasPostedCarryVoucher(period.getId()))
        {
            throw new ServiceException(String.format("期间 %s 已存在期末结转凭证，不能重复结转；如需重做请先红字冲销",
                    label));
        }

        List<GlBalance> foreign = carrySupport.foreignProfitBalances(period.getId());
        if (!foreign.isEmpty())
        {
            throw new ServiceException(String.format("期间 %s 损益类科目【%s】存在外币余额，期末结转只支持本位币",
                    label, foreign.get(0).getSubjectCode()));
        }

        List<GlBalance> pending = carrySupport.pendingProfitBalances(period.getId());
        if (pending.isEmpty())
        {
            throw new ServiceException(String.format("期间 %s 没有需要结转的损益余额", label));
        }

        GlSubject profitSubject = requireCurrentYearProfitSubject();
        List<GlVoucherLine> lines = new ArrayList<>();
        BigDecimal profitDebit = BigDecimal.ZERO;
        BigDecimal profitCredit = BigDecimal.ZERO;
        int lineNo = 0;
        for (GlBalance balance : pending)
        {
            BigDecimal endingDebit = AmountUtils.scale(balance.getEndingDebit());
            BigDecimal endingCredit = AmountUtils.scale(balance.getEndingCredit());
            String summary = String.format("期末结转 %s %s %s", label, balance.getSubjectCode(),
                    balance.getSubjectName());
            if (endingDebit.signum() != 0)
            {
                lines.add(buildLine(++lineNo, balance.getSubjectId(), summary,
                        BigDecimal.ZERO, endingDebit));
                profitCredit = AmountUtils.add(profitCredit, endingDebit);
            }
            else
            {
                lines.add(buildLine(++lineNo, balance.getSubjectId(), summary,
                        endingCredit, BigDecimal.ZERO));
                profitDebit = AmountUtils.add(profitDebit, endingCredit);
            }
        }
        // 损益科目被借记（收入结转）时本年利润贷记；被贷记（成本费用结转）时本年利润借记
        if (profitDebit.signum() != 0)
        {
            lines.add(buildLine(++lineNo, profitSubject.getId(),
                    String.format("期末结转 %s 收入至本年利润", label), BigDecimal.ZERO, profitDebit));
        }
        if (profitCredit.signum() != 0)
        {
            lines.add(buildLine(++lineNo, profitSubject.getId(),
                    String.format("期末结转 %s 成本费用至本年利润", label), profitCredit, BigDecimal.ZERO));
        }

        BigDecimal totalDebit = AmountUtils.add(profitDebit, profitCredit);
        BigDecimal totalCredit = AmountUtils.add(profitCredit, profitDebit);

        Map<String, Object> numberContext = new HashMap<>();
        numberContext.put("businessDate", period.getEndDate());
        GlVoucher voucher = new GlVoucher();
        voucher.setVoucherNo(businessNumberService.generate(FinanceConstants.NUMBER_VOUCHER, numberContext));
        voucher.setVoucherDate(period.getEndDate());
        voucher.setPeriodId(period.getId());
        voucher.setVoucherType(FinanceConstants.VOUCHER_TYPE_GENERAL);
        voucher.setSourceType(FinanceConstants.SOURCE_TYPE_CLOSE_CARRY);
        voucher.setSourceId(period.getId());
        voucher.setSummary(String.format("期末结转 %s 损益至本年利润", label));
        voucher.setTotalDebit(totalDebit);
        voucher.setTotalCredit(totalCredit);
        voucher.setStatus(FinanceConstants.VOUCHER_REVIEWED);
        voucher.setReviewerId(AuditSupport.currentUserId());
        voucher.setReviewedAt(LocalDateTime.now());
        voucher.setIsDeleted(0);
        AuditSupport.stampCreate(voucher);
        voucherMapper.insert(voucher);

        for (GlVoucherLine line : lines)
        {
            line.setVoucherId(voucher.getId());
            line.setIsDeleted(0);
            AuditSupport.stampCreate(line);
            lineMapper.insert(line);
        }

        GlVoucherSource source = new GlVoucherSource();
        source.setVoucherId(voucher.getId());
        source.setSourceSystem(FinanceConstants.SOURCE_SYSTEM);
        source.setSourceType(FinanceConstants.SOURCE_TYPE_CLOSE_CARRY);
        source.setSourceId(period.getId());
        source.setSourceNo(label);
        source.setSourceKey(resolveSourceKey(period.getId()));
        source.setIsDeleted(0);
        AuditSupport.stampCreate(source);
        sourceMapper.insert(source);

        postingSupport.post(voucher, lines);
        return voucher.getId();
    }

    private GlVoucherLine buildLine(int lineNo, Long subjectId, String summary,
            BigDecimal debit, BigDecimal credit)
    {
        GlVoucherLine line = new GlVoucherLine();
        line.setLineNo(lineNo);
        line.setSubjectId(subjectId);
        line.setSummary(summary);
        line.setCurrencyCode(FinanceConstants.CURRENCY_CNY);
        line.setExchangeRate(BigDecimal.ONE);
        line.setDebitAmount(AmountUtils.scale(debit));
        line.setCreditAmount(AmountUtils.scale(credit));
        line.setLocalDebitAmount(line.getDebitAmount());
        line.setLocalCreditAmount(line.getCreditAmount());
        return line;
    }

    /** 序号随历史结转次数递增：结转凭证被红冲后重新结转不会撞来源唯一键 */
    private String resolveSourceKey(Long periodId)
    {
        Long existing = sourceMapper.selectCount(new LambdaQueryWrapper<GlVoucherSource>()
                .eq(GlVoucherSource::getSourceSystem, FinanceConstants.SOURCE_SYSTEM)
                .eq(GlVoucherSource::getSourceType, FinanceConstants.SOURCE_TYPE_CLOSE_CARRY)
                .eq(GlVoucherSource::getSourceId, periodId));
        long attempt = (existing == null ? 0L : existing) + 1;
        return String.format("%s:%s:%s:%s", FinanceConstants.SOURCE_SYSTEM,
                FinanceConstants.SOURCE_TYPE_CLOSE_CARRY, periodId, attempt);
    }

    private GlSubject requireCurrentYearProfitSubject()
    {
        GlSubject subject = subjectMapper.selectOne(new LambdaQueryWrapper<GlSubject>()
                .eq(GlSubject::getSubjectCode, FinanceConstants.SUBJECT_CODE_CURRENT_YEAR_PROFIT)
                .last("LIMIT 1"));
        if (subject == null)
        {
            throw new ServiceException(String.format("未找到科目【%s 本年利润】，无法期末结转",
                    FinanceConstants.SUBJECT_CODE_CURRENT_YEAR_PROFIT));
        }
        if (!Integer.valueOf(1).equals(subject.getEnabled()))
        {
            throw new ServiceException(String.format("科目【%s %s】已停用，无法期末结转",
                    subject.getSubjectCode(), subject.getSubjectName()));
        }
        if (!Integer.valueOf(1).equals(subject.getIsLeaf()))
        {
            throw new ServiceException(String.format("科目【%s %s】不是末级科目，无法期末结转",
                    subject.getSubjectCode(), subject.getSubjectName()));
        }
        return subject;
    }
}
