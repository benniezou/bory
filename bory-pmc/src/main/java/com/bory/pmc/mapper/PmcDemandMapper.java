package com.bory.pmc.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pmc.domain.PmcDemand;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * PMC 需求池主表 Mapper
 * <p>
 * 列表过滤（单号/来源/状态/优先级/交期区间）与排序全部落在 pmc_demand 单表列上，
 * 用 LambdaQueryWrapper 即可覆盖，不需要自定义 XML；
 * 「明细行数 + 数量合计」由 PmcDemandLineMapper 侧一次聚合回填（见 PmcDemandServiceImpl.toVoList）。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface PmcDemandMapper extends BaseMapper<PmcDemand>
{
    /**
     * 删除前清理同单号的历史逻辑删除行，避免 uk_pmc_demand_no 二次软删 1062。
     */
    int purgeDeletedDemandKeys(@Param("ids") List<Long> ids);
}
