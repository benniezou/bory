package com.bory.fms.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FmsConstants;
import com.bory.fms.domain.FmGlClose;
import com.bory.fms.domain.FmGlPeriod;
import com.bory.fms.domain.FmGlSubject;
import com.bory.fms.domain.FmGlVoucher;
import com.bory.fms.domain.dto.FmsDashboardSummary;
import com.bory.fms.mapper.FmGlCloseMapper;
import com.bory.fms.mapper.FmGlLedgerMapper;
import com.bory.fms.mapper.FmGlPeriodMapper;
import com.bory.fms.mapper.FmGlSubjectMapper;
import com.bory.fms.mapper.FmGlVoucherMapper;
import com.bory.fms.service.IFmDashboardService;
import com.bory.fms.support.AmountUtils;
import com.bory.fms.support.FmsPeriodUtils;
import org.springframework.stereotype.Service;

@Service
public class FmDashboardServiceImpl implements IFmDashboardService
{
    private final FmGlPeriodMapper periodMapper;
    private final FmGlVoucherMapper voucherMapper;
    private final FmGlLedgerMapper ledgerMapper;
    private final FmGlSubjectMapper subjectMapper;
    private final FmGlCloseMapper closeMapper;

    public FmDashboardServiceImpl(FmGlPeriodMapper periodMapper, FmGlVoucherMapper voucherMapper,
            FmGlLedgerMapper ledgerMapper, FmGlSubjectMapper subjectMapper, FmGlCloseMapper closeMapper)
    {
        this.periodMapper = periodMapper;
        this.voucherMapper = voucherMapper;
        this.ledgerMapper = ledgerMapper;
        this.subjectMapper = subjectMapper;
        this.closeMapper = closeMapper;
    }

    @Override
    public FmsDashboardSummary summary(Long periodId)
    {
        FmGlPeriod period = periodId == null
                ? periodMapper.selectOne(new LambdaQueryWrapper<FmGlPeriod>()
                        .orderByDesc(FmGlPeriod::getFiscalYear)
                        .orderByDesc(FmGlPeriod::getPeriodNo)
                        .last("LIMIT 1"))
                : periodMapper.selectById(periodId);
        if (period == null)
        {
            throw new ServiceException("还没有会计期间，请先在【会计期间】页面生成年度期间");
        }
        FmsDashboardSummary summary = new FmsDashboardSummary();
        summary.setPeriodId(period.getId());
        summary.setPeriodName(FmsPeriodUtils.label(period));
        summary.setPeriodStatus(period.getPeriodStatus());
        FmGlClose close = closeMapper.selectOne(new LambdaQueryWrapper<FmGlClose>()
                .eq(FmGlClose::getPeriodId, period.getId())
                .last("LIMIT 1"));
        summary.setCloseStatus(close == null ? FmsConstants.CLOSE_PENDING : close.getCloseStatus());
        summary.setDraftCount(countByStatus(period.getId(), FmsConstants.VOUCHER_DRAFT));
        summary.setReviewedCount(countByStatus(period.getId(), FmsConstants.VOUCHER_REVIEWED));
        summary.setPostedCount(countByStatus(period.getId(), FmsConstants.VOUCHER_POSTED));
        summary.setReversedCount(countByStatus(period.getId(), FmsConstants.VOUCHER_REVERSED));
        summary.setPeriodDebit(AmountUtils.scale(ledgerMapper.sumLocalDebit(period.getId())));
        summary.setPeriodCredit(AmountUtils.scale(ledgerMapper.sumLocalCredit(period.getId())));
        Long total = subjectMapper.selectCount(new LambdaQueryWrapper<FmGlSubject>());
        Long enabled = subjectMapper.selectCount(new LambdaQueryWrapper<FmGlSubject>()
                .eq(FmGlSubject::getEnabled, 1));
        summary.setSubjectCount(total == null ? 0 : total.intValue());
        summary.setEnabledSubjectCount(enabled == null ? 0 : enabled.intValue());
        return summary;
    }

    private int countByStatus(Long periodId, String status)
    {
        Long count = voucherMapper.selectCount(new LambdaQueryWrapper<FmGlVoucher>()
                .eq(FmGlVoucher::getPeriodId, periodId)
                .eq(FmGlVoucher::getStatus, status));
        return count == null ? 0 : count.intValue();
    }
}
