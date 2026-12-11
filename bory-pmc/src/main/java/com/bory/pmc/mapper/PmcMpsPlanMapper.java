package com.bory.pmc.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pmc.domain.PmcMpsPlan;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * PMC 主生产计划主表 Mapper
 * <p>
 * 列表过滤（计划号/名称模糊、状态精确）与排序都落在 pmc_mps_plan 单表列上，
 * LambdaQueryWrapper 即可覆盖，故本接口不配 XML；
 * 「行数 + 净需求合计」这类行表聚合归 {@link PmcMpsLineMapper#selectPlanStats}（聚合对象是明细行）。
 * </p>
 * <p>
 * 计划的删除是逻辑删除（del_flag='2'）：plan_no 全局唯一，同一计划号不会二次删除，
 * 不存在 pmc_mps_line 那种「uk 含 del_flag 导致二次逻辑删除撞唯一键」的问题。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface PmcMpsPlanMapper extends BaseMapper<PmcMpsPlan>
{
    /**
     * 删除前清理同计划号的历史逻辑删除行，避免 uk_pmc_mps_plan_no 二次软删 1062。
     */
    int purgeDeletedPlanKeys(@Param("ids") List<Long> ids);
}
