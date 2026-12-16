package com.bory.mes.production.integration;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;

import com.bory.mes.mold.domain.vo.MoldProductionOrderView;
import com.bory.mes.mold.service.IMoldProductionQueryPort;
import com.bory.mes.production.domain.ProductionOrder;
import com.bory.mes.production.mapper.ProductionOrderMapper;
import com.bory.mes.production.mapper.ProductionWorkReportMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 模具模块的工单查询端口实现（模具并入 bory-asset 后的跨模块数据出口）。
 * <p>
 * 模具并入资产模块后不能再反向依赖本模块，上模校验与下模结算需要的工单/报工
 * 数据统一经由 {@link IMoldProductionQueryPort} 提供；本类只做查询委托，
 * 不承载业务规则，口径与 ProductionWorkReportMapper 的汇总 SQL 完全一致。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@Service
public class MoldProductionQueryAdapter implements IMoldProductionQueryPort
{
    @Autowired
    private ProductionOrderMapper productionOrderMapper;

    @Autowired
    private ProductionWorkReportMapper productionWorkReportMapper;

    @Override
    public MoldProductionOrderView selectOrder(Long orderId)
    {
        if (orderId == null)
        {
            return null;
        }
        ProductionOrder order = productionOrderMapper.selectById(orderId);
        if (order == null)
        {
            return null;
        }
        return new MoldProductionOrderView(order.getId(), order.getMoNo(), order.getMoStatus(),
                order.getProductId());
    }

    @Override
    public Map<Long, String> selectOrderNos(Collection<Long> orderIds)
    {
        if (orderIds == null || orderIds.isEmpty())
        {
            return Map.of();
        }
        return productionOrderMapper.selectBatchIds(orderIds).stream()
                .collect(Collectors.toMap(ProductionOrder::getId, ProductionOrder::getMoNo,
                        (left, right) -> left));
    }

    @Override
    public BigDecimal sumQualifiedQty(Long moId)
    {
        return moId == null ? BigDecimal.ZERO : productionWorkReportMapper.sumQualifiedQty(moId);
    }

    @Override
    public BigDecimal sumScrapQty(Long moId)
    {
        return moId == null ? BigDecimal.ZERO : productionWorkReportMapper.sumScrapQty(moId);
    }
}
