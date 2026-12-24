package com.bory.fms.workbench.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FinanceConstants;
import com.bory.fms.gl.domain.GlClose;
import com.bory.fms.gl.domain.GlPeriod;
import com.bory.fms.gl.domain.GlSubject;
import com.bory.fms.gl.domain.GlVoucher;
import com.bory.fms.workbench.domain.dto.DashboardSummary;
import com.bory.fms.gl.mapper.GlCloseMapper;
import com.bory.fms.gl.mapper.GlLedgerMapper;
import com.bory.fms.gl.mapper.GlPeriodMapper;
import com.bory.fms.gl.mapper.GlSubjectMapper;
import com.bory.fms.gl.mapper.GlVoucherMapper;
import com.bory.fms.workbench.service.IDashboardSummaryService;
import com.bory.fms.support.AmountUtils;
import com.bory.fms.support.PeriodUtils;
import org.springframework.stereotype.Service;

@Service
public class DashboardSummaryServiceImpl implements IDashboardSummaryService
{
    private final GlPeriodMapper periodMapper;
    private final GlVoucherMapper voucherMapper;
    private final GlLedgerMapper ledgerMapper;
    private final GlSubjectMapper subjectMapper;
    private final GlCloseMapper closeMapper;

    public DashboardSummaryServiceImpl(GlPeriodMapper periodMapper, GlVoucherMapper voucherMapper,
            GlLedgerMapper ledgerMapper, GlSubjectMapper subjectMapper, GlCloseMapper closeMapper)
    {
        this.periodMapper = periodMapper;
        this.voucherMapper = voucherMapper;
        this.ledgerMapper = ledgerMapper;
        this.subjectMapper = subjectMapper;
        this.closeMapper = closeMapper;
    }

    @Override
    public DashboardSummary summary(Long periodId)
    {
        GlPeriod period = periodId == null
                ? periodMapper.selectOne(new LambdaQueryWrapper<GlPeriod>()
                        .orderByDesc(GlPeriod::getFiscalYear)
                        .orderByDesc(GlPeriod::getPeriodNo)
                        .last("LIMIT 1"))
                : periodMapper.selectById(periodId);
        if (period == null)
        {
            throw new ServiceException("还没有会计期间，请先在【会计期间】页面生成年度期间");
        }
        DashboardSummary summary = new DashboardSummary();
        summary.setPeriodId(period.getId());
        summary.setPeriodName(PeriodUtils.label(period));
        summary.setPeriodStatus(period.getPeriodStatus());
        GlClose close = closeMapper.selectOne(new LambdaQueryWrapper<GlClose>()
                .eq(GlClose::getPeriodId, period.getId())
                .last("LIMIT 1"));
        summary.setCloseStatus(close == null ? FinanceConstants.CLOSE_PENDING : close.getCloseStatus());
        summary.setDraftCount(countByStatus(period.getId(), FinanceConstants.VOUCHER_DRAFT));
        summary.setReviewedCount(countByStatus(period.getId(), FinanceConstants.VOUCHER_REVIEWED));
        summary.setPostedCount(countByStatus(period.getId(), FinanceConstants.VOUCHER_POSTED));
        summary.setReversedCount(countByStatus(period.getId(), FinanceConstants.VOUCHER_REVERSED));
        summary.setPeriodDebit(AmountUtils.scale(ledgerMapper.sumLocalDebit(period.getId())));
        summary.setPeriodCredit(AmountUtils.scale(ledgerMapper.sumLocalCredit(period.getId())));
        Long total = subjectMapper.selectCount(new LambdaQueryWrapper<GlSubject>());
        Long enabled = subjectMapper.selectCount(new LambdaQueryWrapper<GlSubject>()
                .eq(GlSubject::getEnabled, 1));
        summary.setSubjectCount(total == null ? 0 : total.intValue());
        summary.setEnabledSubjectCount(enabled == null ? 0 : enabled.intValue());
        return summary;
    }

    private int countByStatus(Long periodId, String status)
    {
        Long count = voucherMapper.selectCount(new LambdaQueryWrapper<GlVoucher>()
                .eq(GlVoucher::getPeriodId, periodId)
                .eq(GlVoucher::getStatus, status));
        return count == null ? 0 : count.intValue();
    }
}
