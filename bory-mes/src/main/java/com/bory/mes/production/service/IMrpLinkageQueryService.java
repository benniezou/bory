package com.bory.mes.production.service;

import java.util.List;

import com.bory.mes.production.domain.ProductionOrderStateLog;
import com.bory.mes.production.domain.vo.MrpCompareResultVO;
import com.bory.mes.production.domain.vo.ProductionOrderMrpTraceVO;

/**
 * MRP 联动查询服务
 * <p>
 * 只读聚合：批次对比在 Service 侧补 delta/changeType，工单溯源一次取全来源建议、
 * 父链与子工单，避免前端多次往返与口径散落。
 * </p>
 *
 * @author bory
 * @date 2026-12-03
 */
public interface IMrpLinkageQueryService
{
    /**
     * 对比两个运算批次的净需求与建议差异。
     *
     * @param runIdA 基准批次ID
     * @param runIdB 对比批次ID
     */
    MrpCompareResultVO compareBatches(Long runIdA, Long runIdB);

    /**
     * 工单 MRP 溯源：来源建议、父工单链与直接子工单。
     */
    ProductionOrderMrpTraceVO selectOrderTrace(Long orderId);

    /**
     * 工单状态流转日志（倒序）。
     */
    List<ProductionOrderStateLog> selectStateLogs(Long orderId);
}
