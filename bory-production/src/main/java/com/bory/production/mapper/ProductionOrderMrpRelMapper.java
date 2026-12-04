package com.bory.production.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.production.domain.ProductionOrderMrpRel;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 工单与 MRP 建议关联 Mapper
 * <p>
 * 关系表只追加不修改：一个生产建议最多下推成一张工单（uk_pomr_suggestion 兜底），
 * 溯源查询按工单或批次两个方向走索引。
 * </p>
 *
 * @author bory
 * @date 2026-12-03
 */
@Mapper
public interface ProductionOrderMrpRelMapper extends BaseMapper<ProductionOrderMrpRel>
{
    /**
     * 按工单查询其来源建议关系（详情页溯源）。
     */
    @Select("select * from production_order_mrp_rel where order_id = #{orderId} order by id")
    List<ProductionOrderMrpRel> selectByOrderId(@Param("orderId") Long orderId);

    /**
     * 按运算批次查询该批次下推生成的工单关系（批次对比下钻）。
     */
    @Select("select * from production_order_mrp_rel where mrp_batch_no = #{mrpBatchNo} order by id")
    List<ProductionOrderMrpRel> selectByBatchNo(@Param("mrpBatchNo") String mrpBatchNo);

    /**
     * 判断某条生产建议是否已下推（幂等预查）。
     */
    @Select("select count(*) from production_order_mrp_rel where suggestion_id = #{suggestionId}")
    int countBySuggestionId(@Param("suggestionId") Long suggestionId);

    /**
     * 按建议ID取关联行（合单时建议不是工单的首条建议，不能只看 mrp_suggestion_id）。
     */
    @Select("select * from production_order_mrp_rel where suggestion_id = #{suggestionId} limit 1")
    ProductionOrderMrpRel selectBySuggestionId(@Param("suggestionId") Long suggestionId);
}
