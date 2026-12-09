package com.bory.pmc.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pmc.domain.PmcSchedulePlan;
import org.apache.ibatis.annotations.Mapper;

/**
 * PMC 排程计划 Mapper
 * <p>
 * 计划列表/详情一律走 MyBatis-Plus LambdaQueryWrapper（单表），无自定义 XML；
 * mpsPlanNo 补数与任务计数分别走 {@link PmcScheduleSourceMapper} / {@link PmcScheduleTaskMapper}。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface PmcSchedulePlanMapper extends BaseMapper<PmcSchedulePlan>
{
}
