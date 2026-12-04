package com.bory.production.mapper;

import java.util.List;

import com.bory.production.domain.vo.MrpBomItemRowVO;
import com.bory.production.domain.vo.MrpSupplySumVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * MRP 引擎源数据只读查询 Mapper
 * <p>
 * 跨模块读表在本仓有先例（ProductionOrderMaterialMapper 聚合时 join inv_reservation），
 * 这里集中承载引擎需要的三类读查询，避免在循环里逐物料查库：
 * 默认已发布 BOM 展开行、在途采购、已占用建议。
 * 物料集合一律由调用方分批传入（每批 500 个），不提供全表扫描入口。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@Mapper
public interface MrpSourceMapper
{
    /**
     * 按父件批量取默认已发布制造 BOM 的子件行。
     * <p>
     * 只认抹掉草稿/归档/非默认版本后的唯一生效版本；BOM 头与行均无逻辑删除
     * （行表物理删除），头表 del_flag 由条件显式过滤。
     * </p>
     */
    @Select("<script>"
            + "select b.id as bomId, b.parent_material_id as parentMaterialId, b.base_qty as baseQty, "
            + "       i.child_material_id as childMaterialId, i.numerator_qty as numeratorQty, "
            + "       i.denominator_qty as denominatorQty, i.scrap_rate as scrapRate, i.supply_type as supplyType "
            + "  from material_bom b "
            + "  join material_bom_item i on i.bom_id = b.id "
            + " where b.del_flag = '0' and b.bom_status = '2' and b.is_default = '1' and b.bom_type = '1' "
            + "   and b.parent_material_id in "
            + "   <foreach collection='parentIds' item='pid' open='(' separator=',' close=')'>#{pid}</foreach> "
            + " order by b.parent_material_id, i.line_no"
            + "</script>")
    List<MrpBomItemRowVO> selectDefaultBomItemsByParents(@Param("parentIds") List<Long> parentIds);

    /**
     * 在途采购按物料汇总：已生效、未完成（待执行/部分到货）且未收完的行。
     * <p>
     * 库里存在 2015 年起的历史在途单据（2.3 万行），必须用到货日期时间窗裁剪，
     * 否则十几年前的未关单会把真实缺口全部掩掉；未填到货日的行视为有效。
     * </p>
     */
    @Select("<script>"
            + "select i.material_id as materialId, coalesce(sum(i.order_qty - i.received_qty), 0) as qty, "
            + "       min(coalesce(i.delivery_date, o.delivery_date)) as availableDate, count(*) as sourceCount "
            + "  from purchase_order o "
            + "  join purchase_order_item i on i.po_id = o.id "
            + " where o.del_flag = '0' and o.audit_status = '2' and o.po_status in ('0','1') "
            + "   and i.order_qty > i.received_qty "
            + "   and (coalesce(i.delivery_date, o.delivery_date) is null "
            + "        or coalesce(i.delivery_date, o.delivery_date) >= date_sub(curdate(), interval #{windowDays} day)) "
            + "   and i.material_id in "
            + "   <foreach collection='materialIds' item='mid' open='(' separator=',' close=')'>#{mid}</foreach> "
            + " group by i.material_id"
            + "</script>")
    List<MrpSupplySumVO> selectPoInTransit(@Param("materialIds") List<Long> materialIds,
            @Param("windowDays") int windowDays);

    /**
     * 已占用建议按物料汇总：OPEN + 已转采购申请且申请未删（口径与 P4a 扣减一致），
     * 重跑时不重复建议；申请被删除后缺口自动重新浮现。
     */
    @Select("<script>"
            + "select s.material_id as materialId, coalesce(sum(s.shortage_qty), 0) as qty, "
            + "       min(s.required_date) as availableDate, count(*) as sourceCount "
            + "  from mrp_purchase_suggestion s "
            + "  left join purchase_requisition r on r.id = s.requisition_id and r.del_flag = '0' "
            + " where s.del_flag = '0' "
            + "   and (s.status = 'OPEN' or (s.status = 'CONVERTED' and r.id is not null)) "
            + "   and s.material_id in "
            + "   <foreach collection='materialIds' item='mid' open='(' separator=',' close=')'>#{mid}</foreach> "
            + " group by s.material_id"
            + "</script>")
    List<MrpSupplySumVO> selectClaimedSuggestions(@Param("materialIds") List<Long> materialIds);

    /**
     * 未下推的生产建议按物料汇总：OPEN 建议是已承诺但未建单的产出，
     * 必须回补为供应，否则每轮重跑都会重复建议同一制造件。
     */
    @Select("<script>"
            + "select s.material_id as materialId, coalesce(sum(s.suggested_qty), 0) as qty, "
            + "       min(s.required_date) as availableDate, count(*) as sourceCount "
            + "  from mrp_production_suggestion s "
            + " where s.del_flag = '0' and s.status = 'OPEN' "
            + "   and s.material_id in "
            + "   <foreach collection='materialIds' item='mid' open='(' separator=',' close=')'>#{mid}</foreach> "
            + " group by s.material_id"
            + "</script>")
    List<MrpSupplySumVO> selectOpenProductionSuggestions(@Param("materialIds") List<Long> materialIds);

    /**
     * MRP 下推工单的剩余产出按物料汇总（计划量 − 已完工入库量）。
     * <p>
     * 只统计 mrp_suggestion_id 非空的工单：销售/手工建单的产出是履约交付，
     * 不能当作可分配供应。建议转工单后 OPEN 供应失效，由本查询接管，
     * 完工入库后剩余量自然归零，改由库存接手，不重复计算。
     * </p>
     */
    @Select("<script>"
            + "select o.product_id as materialId, "
            + "       coalesce(sum(greatest(o.plan_qty - coalesce(o.completed_qty, 0), 0)), 0) as qty, "
            + "       min(o.plan_end_date) as availableDate, count(*) as sourceCount "
            + "  from production_order o "
            + " where o.del_flag = '0' and o.mrp_suggestion_id is not null "
            + "   and o.mo_status in ('DRAFT','RELEASED','IN_PROGRESS','PARTIAL_COMPLETED') "
            + "   and o.product_id in "
            + "   <foreach collection='materialIds' item='mid' open='(' separator=',' close=')'>#{mid}</foreach> "
            + " group by o.product_id"
            + "</script>")
    List<MrpSupplySumVO> selectMrpWorkOrderSupply(@Param("materialIds") List<Long> materialIds);
}
