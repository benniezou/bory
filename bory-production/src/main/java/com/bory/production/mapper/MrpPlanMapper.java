package com.bory.production.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.production.domain.MrpPlan;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * MRP 计划 Mapper
 * <p>
 * 运算提交前先锁计划行：running_run_id 是并发闸门，锁内判空 + 回写，
 * 避免同一计划被两次点击同时推进（同步运算下只有一次能拿到锁）。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@Mapper
public interface MrpPlanMapper extends BaseMapper<MrpPlan>
{
    /**
     * 按ID锁定计划行。
     */
    @Select("select * from mrp_plan where id = #{id} and del_flag = '0' for update")
    MrpPlan selectByIdForUpdate(@Param("id") Long id);
}
