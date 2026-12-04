package com.bory.production.mapper;

import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.production.domain.ProductionOrderStateLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 生产工单状态日志 Mapper（只追加，不提供更新/删除）。
 *
 * @author bory
 * @date 2026-12-03
 */
@Mapper
public interface ProductionOrderStateLogMapper extends BaseMapper<ProductionOrderStateLog>
{
    /**
     * 幂等键命中计数：同一工单同一幂等键只允许一次状态流转。
     */
    @Select("select count(*) from production_order_state_log where order_id = #{orderId} and idempotency_key = #{idempotencyKey}")
    int countByIdempotencyKey(@Param("orderId") Long orderId, @Param("idempotencyKey") String idempotencyKey);

    /**
     * 工单最近的状态流转日志（详情页审计时间线）。
     */
    @Select("select * from production_order_state_log where order_id = #{orderId} order by operate_time desc, id desc limit 50")
    List<ProductionOrderStateLog> selectRecentByOrderId(@Param("orderId") Long orderId);
}
