package com.bory.pmc.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pmc.domain.PmcSchedulePlan;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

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
    /**
     * 计划头行锁：自动排程/发布等计划级写操作先锁计划行，串行化同一计划的
     * 并发重排（purge/重建互踩）与草稿→发布状态迁移；调用方必须处于事务内。
     */
    @Select("select * from pmc_schedule_plan where id = #{id} and del_flag = '0' for update")
    PmcSchedulePlan selectByIdForUpdate(@Param("id") Long id);

    /**
     * 删除前清理同计划号的历史逻辑删除行，避免 uk_pmc_schedule_plan_no 二次软删 1062。
     */
    int purgeDeletedPlanKeys(@Param("ids") List<Long> ids);
}
