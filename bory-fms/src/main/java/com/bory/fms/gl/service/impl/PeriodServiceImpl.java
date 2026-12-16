package com.bory.fms.gl.service.impl;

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
import com.bory.fms.constant.FinanceConstants;
import com.bory.fms.gl.domain.GlClose;
import com.bory.fms.gl.domain.GlPeriod;
import com.bory.fms.gl.mapper.GlCloseMapper;
import com.bory.fms.gl.mapper.GlPeriodMapper;
import com.bory.fms.gl.service.IPeriodService;
import com.bory.fms.support.AuditSupport;
import com.bory.fms.support.PeriodUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PeriodServiceImpl implements IPeriodService
{
    private final GlPeriodMapper periodMapper;
    private final GlCloseMapper closeMapper;

    public PeriodServiceImpl(GlPeriodMapper periodMapper, GlCloseMapper closeMapper)
    {
        this.periodMapper = periodMapper;
        this.closeMapper = closeMapper;
    }

    @Override
    public List<GlPeriod> selectList(Integer fiscalYear)
    {
        List<GlPeriod> periods = periodMapper.selectList(new LambdaQueryWrapper<GlPeriod>()
                .eq(fiscalYear != null, GlPeriod::getFiscalYear, fiscalYear)
                .orderByDesc(GlPeriod::getFiscalYear)
                .orderByAsc(GlPeriod::getPeriodNo));
        fillCloseStatus(periods);
        return periods;
    }

    @Override
    public IPage<GlPeriod> selectPage(Page<GlPeriod> page, GlPeriod query)
    {
        IPage<GlPeriod> result = periodMapper.selectPage(page, new LambdaQueryWrapper<GlPeriod>()
                .eq(query.getFiscalYear() != null, GlPeriod::getFiscalYear, query.getFiscalYear())
                .eq(query.getPeriodNo() != null, GlPeriod::getPeriodNo, query.getPeriodNo())
                .eq(query.getPeriodStatus() != null && !query.getPeriodStatus().isEmpty(),
                        GlPeriod::getPeriodStatus, query.getPeriodStatus())
                .orderByDesc(GlPeriod::getFiscalYear)
                .orderByAsc(GlPeriod::getPeriodNo));
        fillCloseStatus(result.getRecords());
        return result;
    }

    @Override
    public GlPeriod selectById(Long id)
    {
        GlPeriod period = id == null ? null : periodMapper.selectById(id);
        if (period == null)
        {
            throw new ServiceException("会计期间不存在");
        }
        return period;
    }

    @Override
    public List<GlPeriod> selectByIds(Collection<Long> ids)
    {
        if (ids == null || ids.isEmpty())
        {
            return List.of();
        }
        return periodMapper.selectBatchIds(ids);
    }

    @Override
    public GlPeriod findByDate(LocalDate date)
    {
        if (date == null)
        {
            throw new ServiceException("业务日期不能为空");
        }
        GlPeriod period = periodMapper.selectOne(new LambdaQueryWrapper<GlPeriod>()
                .le(GlPeriod::getStartDate, date)
                .ge(GlPeriod::getEndDate, date)
                .last("LIMIT 1"));
        if (period == null)
        {
            throw new ServiceException(String.format("日期 %s 不在任何会计期间内，请先在会计期间页面生成本年度期间",
                    date));
        }
        return period;
    }

    @Override
    public GlPeriod selectByYearNo(Integer fiscalYear, Integer periodNo)
    {
        return periodMapper.selectOne(new LambdaQueryWrapper<GlPeriod>()
                .eq(GlPeriod::getFiscalYear, fiscalYear)
                .eq(GlPeriod::getPeriodNo, periodNo)
                .last("LIMIT 1"));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<GlPeriod> generate(Integer fiscalYear)
    {
        if (fiscalYear == null || fiscalYear < 2000 || fiscalYear > 2100)
        {
            throw new ServiceException("会计年度必须在 2000 到 2100 之间");
        }
        List<GlPeriod> created = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        for (int month = 1; month <= 12; month++)
        {
            if (selectByYearNo(fiscalYear, month) != null)
            {
                continue;
            }
            GlPeriod period = new GlPeriod();
            period.setFiscalYear(fiscalYear);
            period.setPeriodNo(month);
            period.setStartDate(LocalDate.of(fiscalYear, month, 1));
            period.setEndDate(PeriodUtils.monthEnd(fiscalYear, month));
            period.setPeriodStatus(FinanceConstants.PERIOD_OPEN);
            period.setOpenedAt(now);
            period.setIsDeleted(0);
            AuditSupport.stampCreate(period);
            periodMapper.insert(period);
            created.add(period);
        }
        return created;
    }

    private void fillCloseStatus(List<GlPeriod> periods)
    {
        if (periods == null || periods.isEmpty())
        {
            return;
        }
        List<Long> ids = periods.stream().map(GlPeriod::getId).toList();
        Map<Long, String> closeStatus = new HashMap<>();
        for (GlClose close : closeMapper.selectList(new LambdaQueryWrapper<GlClose>()
                .in(GlClose::getPeriodId, ids)))
        {
            closeStatus.put(close.getPeriodId(), close.getCloseStatus());
        }
        for (GlPeriod period : periods)
        {
            period.setCloseStatus(closeStatus.get(period.getId()));
        }
    }
}
