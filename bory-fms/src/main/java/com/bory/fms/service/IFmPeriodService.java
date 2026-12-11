package com.bory.fms.service;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.fms.domain.FmGlPeriod;

/** 会计期间服务 */
public interface IFmPeriodService
{
    List<FmGlPeriod> selectList(Integer fiscalYear);

    IPage<FmGlPeriod> selectPage(Page<FmGlPeriod> page, FmGlPeriod query);

    FmGlPeriod selectById(Long id);

    /** 按ID批量查询期间（列表展示用），不存在的 ID 直接缺席 */
    List<FmGlPeriod> selectByIds(Collection<Long> ids);

    /** 按日期定位期间（含边界），找不到抛业务异常 */
    FmGlPeriod findByDate(LocalDate date);

    FmGlPeriod selectByYearNo(Integer fiscalYear, Integer periodNo);

    /** 生成某年度 12 个期间（已存在的跳过），返回新建列表 */
    List<FmGlPeriod> generate(Integer fiscalYear);
}
