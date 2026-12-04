package com.bory.production.mapper;

import java.util.List;

import com.bory.production.domain.vo.MrpCompareRowVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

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
    @Select("<script>"
            + "select m.material_id as materialId, "
            + "       max(m.material_code) as materialCode, "
            + "       max(m.material_name) as materialName, "
            + "       max(m.base_uom) as baseUom, "
            + "       coalesce(sum(case when m.plan_run_id = #{runIdA} then m.gross_qty else 0 end), 0) as aGrossQty, "
            + "       coalesce(sum(case when m.plan_run_id = #{runIdA} then m.net_qty else 0 end), 0) as aNetQty, "
            + "       coalesce(sum(case when m.plan_run_id = #{runIdA} then m.purchase_qty else 0 end), 0) as aPurchaseQty, "
            + "       coalesce(sum(case when m.plan_run_id = #{runIdA} then m.production_qty else 0 end), 0) as aProductionQty, "
            + "       coalesce(sum(case when m.plan_run_id = #{runIdB} then m.gross_qty else 0 end), 0) as bGrossQty, "
            + "       coalesce(sum(case when m.plan_run_id = #{runIdB} then m.net_qty else 0 end), 0) as bNetQty, "
            + "       coalesce(sum(case when m.plan_run_id = #{runIdB} then m.purchase_qty else 0 end), 0) as bPurchaseQty, "
            + "       coalesce(sum(case when m.plan_run_id = #{runIdB} then m.production_qty else 0 end), 0) as bProductionQty "
            + "  from ("
            + "        select material_id, material_code, material_name, base_uom, plan_run_id, "
            + "               gross_qty, net_qty, 0 as purchase_qty, 0 as production_qty "
            + "          from mrp_requirement "
            + "         where plan_run_id in (#{runIdA}, #{runIdB}) "
            + "        union all "
            + "        select material_id, material_code, material_name, base_uom, plan_run_id, "
            + "               0, 0, shortage_qty, 0 "
            + "          from mrp_purchase_suggestion "
            + "         where del_flag = '0' and plan_run_id in (#{runIdA}, #{runIdB}) "
            + "        union all "
            + "        select material_id, material_code, material_name, base_uom, plan_run_id, "
            + "               0, 0, 0, suggested_qty "
            + "          from mrp_production_suggestion "
            + "         where del_flag = '0' and plan_run_id in (#{runIdA}, #{runIdB}) "
            + "       ) m "
            + " group by m.material_id "
            + " order by max(m.material_code)"
            + "</script>")
    List<MrpCompareRowVO> compareByRun(@Param("runIdA") Long runIdA, @Param("runIdB") Long runIdB);
}
