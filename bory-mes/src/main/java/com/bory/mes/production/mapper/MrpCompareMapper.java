package com.bory.mes.production.mapper;

import java.util.List;

import com.bory.mes.production.domain.vo.MrpCompareRowVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * MRP 批次对比 Mapper
 * <p>
 * 两个批次各自的可比快照（mrp_requirement / mrp_purchase_suggestion /
 * mrp_production_suggestion）按物料做全外合并，缺侧补 0。
 * 三个来源都命中 plan_run_id 索引，单批次物料量级受 MAX_REQUIREMENT_LINES 约束。
 * </p>
 *
 * @author bory
 * @date 2026-12-03
 */
@Mapper
public interface MrpCompareMapper
{
    /**
     * 对比两个批次的物料级需求与建议数量（金额口径统一 DECIMAL(18,6)）。
     */
    List<MrpCompareRowVO> compareByRun(@Param("runIdA") Long runIdA, @Param("runIdB") Long runIdB);
}
