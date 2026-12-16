package com.bory.pmc.mapper;

import java.util.List;

import com.bory.mes.production.domain.ProductionOrder;
import com.bory.mes.production.domain.ProductionOrderMaterial;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 齐套模拟取数 Mapper（跨模块只读，production / pmc_schedule 表一律不写）
 * <p>
 * 齐套是执行层检查：对象是「具体生产工单还没领的料」，与 MRP 的计划层缺料
 * （{@link PmcMrpReadMapper} 读 mrp_shortage）分表分口径，这里只负责把工单和
 * 用料行按范围圈出来、按优先级排好序，供应分配全部在内存供应池里做。
 * 待领需求口径与 MRP 一致：required_qty − issued_qty + returned_qty，
 * 退料视为需要重新补领，故加回。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface PmcKitSourceMapper
{
    /**
     * 圈定待检查工单：del_flag='0' 且 mo_status ∈ (DRAFT/RELEASED/IN_PROGRESS/PARTIAL_COMPLETED)。
     * <p>
     * 返回顺序即模拟优先级：priority 升序（1 最高，空值按默认 5 处理）→ plan_end_date 升序 → id 升序。
     * 齐套模拟按此顺序逐工单吃供应池，排在前面的工单优先拿到同一批供应。
     * </p>
     *
     * @param scopeType   ALL 全部 / SITE 按车间 / SCHEDULE 按排程计划
     * @param scopeRefId  SITE 传 site.id，SCHEDULE 传 pmc_schedule_plan.id，ALL 传 null
     * @param draftOnly   true 时只圈草稿工单（下达复核：只对未下达的工单给结论）
     */
    List<ProductionOrder> selectKitTargetOrders(@Param("scopeType") String scopeType,
            @Param("scopeRefId") Long scopeRefId, @Param("draftOnly") boolean draftOnly);

    /**
     * 按工单批量取用料行（调用方每批 ≤500 个工单ID），附带查询侧计算的待领量 unissuedQty。
     * 只查未逻辑删除的行，顺序为 mo_id、line_no、id，保证检查单行号稳定。
     */
    List<ProductionOrderMaterial> selectKitMaterialLines(@Param("moIds") List<Long> moIds);

    /**
     * 取范围引用编码快照：SITE 读 site.site_code，SCHEDULE 读 pmc_schedule_plan.plan_no。
     * 返回 null 表示引用对象不存在，调用方据此拒绝发号建单。
     */
    String selectScopeRefNo(@Param("scopeType") String scopeType, @Param("scopeRefId") Long scopeRefId);
}
