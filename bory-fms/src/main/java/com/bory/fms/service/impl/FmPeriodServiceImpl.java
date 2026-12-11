package com.bory.fms.service.impl;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FmsConstants;
import com.bory.fms.domain.FmGlClose;
import com.bory.fms.domain.FmGlPeriod;
import com.bory.fms.mapper.FmGlCloseMapper;
import com.bory.fms.mapper.FmGlPeriodMapper;
import com.bory.fms.service.IFmPeriodService;
import com.bory.fms.support.FmsAuditSupport;
import com.bory.fms.support.FmsPeriodUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FmPeriodServiceImpl implements IFmPeriodService
{
    private final FmGlPeriodMapper periodMapper;
    private final FmGlCloseMapper closeMapper;

    public FmPeriodServiceImpl(FmGlPeriodMapper periodMapper, FmGlCloseMapper closeMapper)
    {
        this.periodMapper = periodMapper;
        this.closeMapper = closeMapper;
    }

    @Override
    public List<FmGlPeriod> selectList(Integer fiscalYear)
    {
        List<FmGlPeriod> periods = periodMapper.selectList(new LambdaQueryWrapper<FmGlPeriod>()
                .eq(fiscalYear != null, FmGlPeriod::getFiscalYear, fiscalYear)
                .orderByDesc(FmGlPeriod::getFiscalYear)
                .orderByAsc(FmGlPeriod::getPeriodNo));
        fillCloseStatus(periods);
        return periods;
    }

    @Override
    public IPage<FmGlPeriod> selectPage(Page<FmGlPeriod> page, FmGlPeriod query)
    {
        IPage<FmGlPeriod> result = periodMapper.selectPage(page, new LambdaQueryWrapper<FmGlPeriod>()
                .eq(query.getFiscalYear() != null, FmGlPeriod::getFiscalYear, query.getFiscalYear())
                .eq(query.getPeriodNo() != null, FmGlPeriod::getPeriodNo, query.getPeriodNo())
                .eq(query.getPeriodStatus() != null && !query.getPeriodStatus().isEmpty(),
                        FmGlPeriod::getPeriodStatus, query.getPeriodStatus())
                .orderByDesc(FmGlPeriod::getFiscalYear)
                .orderByAsc(FmGlPeriod::getPeriodNo));
        fillCloseStatus(result.getRecords());
        return result;
    }

    @Override
    public FmGlPeriod selectById(Long id)
    {
        FmGlPeriod period = id == null ? null : periodMapper.selectById(id);
        if (period == null)
        {
            throw new ServiceException("会计期间不存在");
        }
        return period;
    }

    @Override
    public List<FmGlPeriod> selectByIds(Collection<Long> ids)
    {
        if (ids == null || ids.isEmpty())
        {
            return List.of();
        }
        return periodMapper.selectBatchIds(ids);
    }

    @Override
    public FmGlPeriod findByDate(LocalDate date)
    {
        if (date == null)
        {
            throw new ServiceException("业务日期不能为空");
        }
        FmGlPeriod period = periodMapper.selectOne(new LambdaQueryWrapper<FmGlPeriod>()
                .le(FmGlPeriod::getStartDate, date)
                .ge(FmGlPeriod::getEndDate, date)
                .last("LIMIT 1"));
        if (period == null)
        {
            throw new ServiceException(String.format("日期 %s 不在任何会计期间内，请先在会计期间页面生成本年度期间",
                    date));
        }
        return period;
    }

    @Override
    public FmGlPeriod selectByYearNo(Integer fiscalYear, Integer periodNo)
    {
        return periodMapper.selectOne(new LambdaQueryWrapper<FmGlPeriod>()
                .eq(FmGlPeriod::getFiscalYear, fiscalYear)
                .eq(FmGlPeriod::getPeriodNo, periodNo)
                .last("LIMIT 1"));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<FmGlPeriod> generate(Integer fiscalYear)
    {
        if (fiscalYear == null || fiscalYear < 2000 || fiscalYear > 2100)
        {
            throw new ServiceException("会计年度必须在 2000 到 2100 之间");
        }
        List<FmGlPeriod> created = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        for (int month = 1; month <= 12; month++)
        {
            if (selectByYearNo(fiscalYear, month) != null)
            {
                continue;
            }
            FmGlPeriod period = new FmGlPeriod();
            period.setFiscalYear(fiscalYear);
            period.setPeriodNo(month);
            period.setStartDate(LocalDate.of(fiscalYear, month, 1));
            period.setEndDate(FmsPeriodUtils.monthEnd(fiscalYear, month));
            period.setPeriodStatus(FmsConstants.PERIOD_OPEN);
            period.setOpenedAt(now);
            period.setIsDeleted(0);
            FmsAuditSupport.stampCreate(period);
            periodMapper.insert(period);
            created.add(period);
        }
        return created;
    }

    private void fillCloseStatus(List<FmGlPeriod> periods)
    {
        if (periods == null || periods.isEmpty())
        {
            return;
        }
        List<Long> ids = periods.stream().map(FmGlPeriod::getId).toList();
        Map<Long, String> closeStatus = new HashMap<>();
        for (FmGlClose close : closeMapper.selectList(new LambdaQueryWrapper<FmGlClose>()
                .in(FmGlClose::getPeriodId, ids)))
        {
            closeStatus.put(close.getPeriodId(), close.getCloseStatus());
        }
        for (FmGlPeriod period : periods)
        {
            period.setCloseStatus(closeStatus.get(period.getId()));
        }
    }
}
