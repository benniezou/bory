package com.bory.fms.gl.service;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.fms.gl.domain.GlPeriod;

/** 会计期间服务 */
public interface IPeriodService
{
    List<GlPeriod> selectList(Integer fiscalYear);

    IPage<GlPeriod> selectPage(Page<GlPeriod> page, GlPeriod query);

    GlPeriod selectById(Long id);

    /** 按ID批量查询期间（列表展示用），不存在的 ID 直接缺席 */
    List<GlPeriod> selectByIds(Collection<Long> ids);

    /** 按日期定位期间（含边界），找不到抛业务异常 */
    GlPeriod findByDate(LocalDate date);

    GlPeriod selectByYearNo(Integer fiscalYear, Integer periodNo);

    /** 生成某年度 12 个期间（已存在的跳过），返回新建列表 */
    List<GlPeriod> generate(Integer fiscalYear);
}
