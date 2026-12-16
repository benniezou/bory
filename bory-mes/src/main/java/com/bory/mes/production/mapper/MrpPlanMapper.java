package com.bory.mes.production.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.mes.production.domain.MrpPlan;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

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
    MrpPlan selectByIdForUpdate(@Param("id") Long id);

    /**
     * 删除前清理同计划号的历史逻辑删除行，避免 uk_plan_no 二次软删 1062。
     */
    int purgeDeletedPlanKeys(@Param("ids") List<Long> ids);
}
