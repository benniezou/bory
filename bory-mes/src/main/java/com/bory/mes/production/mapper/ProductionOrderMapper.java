package com.bory.mes.production.mapper;

import java.time.LocalDate;
import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.mes.production.domain.ProductionOrder;
import com.bory.mes.production.domain.vo.WorkshopLoadVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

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
    ProductionOrder selectByIdForUpdate(@Param("id") Long id);

    /**
     * 当前单号前缀下已使用的最大流水（含逻辑删除行，用于发号序列自愈）。
     */
    Long selectMaxMoSerial(@Param("prefix") String prefix);

    /**
     * 删除前清理同工单号的历史逻辑删除行，避免 uk_mo_no 二次软删 1062。
     */
    int purgeDeletedOrderKeys(@Param("ids") List<Long> ids);

    /**
     * 按 MRP 生产建议ID查已建工单（下推幂等的第二道校验，第一道为 rel 表唯一键）。
     */
    ProductionOrder selectByMrpSuggestionId(@Param("suggestionId") Long suggestionId);

    /**
     * 直接子工单列表（父子树逐层组装用）。
     */
    List<ProductionOrder> selectChildrenByParentIds(@Param("parentIds") List<Long> parentIds);

    /**
     * 统计未结案的子工单数（父工单作废/完工前的守卫）。
     */
    int countActiveChildOrders(@Param("parentOrderId") Long parentOrderId);

    /**
     * 未结案工单ID清单：与 MRP 运算口径一致（RELEASED / IN_PROGRESS / PARTIAL_COMPLETED / PAUSED）。
     * <p>
     * 供库存分配服务按来源单据集合汇总有效预占量，避免 MES 直连 inv_reservation。
     * </p>
     */
    List<Long> selectOpenOrderIds();

    /**
     * 向上递归查祖先链（含自身，当前工单在首位）。
     */
    List<ProductionOrder> selectAncestorChain(@Param("orderId") Long orderId);

    /**
     * 向下递归查整棵子树（不含 root 自身）。
     */
    List<ProductionOrder> selectSubtree(@Param("rootId") Long rootId);

    /**
     * 按批次查询下推生成的工单（批次对比下钻）。
     */
    List<ProductionOrder> selectByMrpBatchNo(@Param("mrpBatchNo") String mrpBatchNo);

    /**
     * 车间负荷汇总：按生产车间分组统计工单数与数量，未指定车间时返回全部车间。
     * <p>
     * 只统计未删除工单；在制口径为 RELEASED / IN_PROGRESS / PARTIAL_COMPLETED / PAUSED。
     * </p>
     */
    List<WorkshopLoadVO> selectWorkshopLoadSummary(@Param("workshopSiteId") Long workshopSiteId,
            @Param("beginDate") LocalDate beginDate, @Param("endDate") LocalDate endDate);
}
