package com.bory.production.mapper;

import java.time.LocalDate;
import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.production.domain.ProductionOrder;
import com.bory.production.domain.vo.WorkshopLoadVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 生产工单主档 Mapper
 * <p>
 * 状态流转（下达/领料/报工/完工/作废）一律先 selectByIdForUpdate 锁单再判状态，
 * 与销售的订单/发货同一套口径，避免并发重复锁料或重复入库。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@Mapper
public interface ProductionOrderMapper extends BaseMapper<ProductionOrder>
{
    /**
     * 按ID锁定工单行（状态流转入口用）。
     */
    @Select("select * from production_order where id = #{id} and del_flag = '0' for update")
    ProductionOrder selectByIdForUpdate(@Param("id") Long id);

    /**
     * 按 MRP 生产建议ID查已建工单（下推幂等的第二道校验，第一道为 rel 表唯一键）。
     */
    @Select("select * from production_order where mrp_suggestion_id = #{suggestionId} and del_flag = '0' limit 1")
    ProductionOrder selectByMrpSuggestionId(@Param("suggestionId") Long suggestionId);

    /**
     * 直接子工单列表（父子树逐层组装用）。
     */
    @Select("<script>"
            + "select * from production_order where del_flag = '0' and parent_order_id in "
            + "<foreach collection='parentIds' item='pid' open='(' separator=',' close=')'>#{pid}</foreach>"
            + " order by bom_level, id"
            + "</script>")
    List<ProductionOrder> selectChildrenByParentIds(@Param("parentIds") List<Long> parentIds);

    /**
     * 统计未结案的子工单数（父工单作废/完工前的守卫）。
     */
    @Select("select count(*) from production_order where parent_order_id = #{parentOrderId} and del_flag = '0' "
            + "and mo_status not in ('COMPLETED','CANCELLED')")
    int countActiveChildOrders(@Param("parentOrderId") Long parentOrderId);

    /**
     * 向上递归查祖先链（含自身，当前工单在首位）。
     */
    @Select("with recursive chain as ("
            + "  select * from production_order where id = #{orderId} and del_flag = '0'"
            + "  union all"
            + "  select o.* from production_order o join chain c on o.id = c.parent_order_id where o.del_flag = '0'"
            + ") select * from chain")
    List<ProductionOrder> selectAncestorChain(@Param("orderId") Long orderId);

    /**
     * 向下递归查整棵子树（不含 root 自身）。
     */
    @Select("with recursive tree as ("
            + "  select * from production_order where parent_order_id = #{rootId} and del_flag = '0'"
            + "  union all"
            + "  select o.* from production_order o join tree t on o.parent_order_id = t.id where o.del_flag = '0'"
            + ") select * from tree")
    List<ProductionOrder> selectSubtree(@Param("rootId") Long rootId);

    /**
     * 按批次查询下推生成的工单（批次对比下钻）。
     */
    @Select("select * from production_order where mrp_batch_no = #{mrpBatchNo} and del_flag = '0' order by bom_level, id")
    List<ProductionOrder> selectByMrpBatchNo(@Param("mrpBatchNo") String mrpBatchNo);

    /**
     * 车间负荷汇总：按生产车间分组统计工单数与数量，未指定车间时返回全部车间。
     * <p>
     * 只统计未删除工单；在制口径为 RELEASED / IN_PROGRESS / PARTIAL_COMPLETED。
     * </p>
     */
    @Select("<script>"
            + "select o.workshop_site_id as workshopSiteId, "
            + "       o.workshop_site_code as workshopSiteCode, "
            + "       o.workshop_site_name as workshopSiteName, "
            + "       count(*) as moCount, "
            + "       sum(case when o.mo_status in ('RELEASED','IN_PROGRESS','PARTIAL_COMPLETED') then 1 else 0 end) as openMoCount, "
            + "       coalesce(sum(o.plan_qty), 0) as planQty, "
            + "       coalesce(sum(o.completed_qty), 0) as completedQty, "
            + "       coalesce(sum(o.scrap_qty), 0) as scrapQty "
            + "  from production_order o "
            + " where o.del_flag = '0' "
            + "<if test='workshopSiteId != null'> and o.workshop_site_id = #{workshopSiteId} </if>"
            + "<if test='beginDate != null'> and o.plan_start_date &gt;= #{beginDate} </if>"
            + "<if test='endDate != null'> and o.plan_end_date &lt;= #{endDate} </if>"
            + " group by o.workshop_site_id, o.workshop_site_code, o.workshop_site_name "
            + " order by moCount desc, o.workshop_site_name"
            + "</script>")
    List<WorkshopLoadVO> selectWorkshopLoadSummary(@Param("workshopSiteId") Long workshopSiteId,
            @Param("beginDate") LocalDate beginDate, @Param("endDate") LocalDate endDate);
}
