package com.bory.mes.mold.service;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;

import com.bory.mes.mold.domain.vo.MoldProductionOrderView;

/**
 * 生产工单只读查询端口
 * <p>
 * 模具并入资产模块后不能直接依赖 bory-production（否则与 purchase → asset
 * 构成模块环），上模校验与下模结算需要的工单/报工数据由生产模块实现本端口提供。
 * 运行期由 Spring 注入唯一实现，资产模块单独测试时使用替身。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
public interface IMoldProductionQueryPort
{
    /**
     * 工单快照，不存在返回 null。
     */
    MoldProductionOrderView selectOrder(Long orderId);

    /**
     * 批量带出工单号：id → moNo；查不到的 id 不出现在结果中。
     */
    Map<Long, String> selectOrderNos(Collection<Long> orderIds);

    /**
     * 某工单累计报工合格数量。
     */
    BigDecimal sumQualifiedQty(Long moId);

    /**
     * 某工单累计报工报废数量。
     */
    BigDecimal sumScrapQty(Long moId);
}
