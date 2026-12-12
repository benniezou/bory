package com.bory.sales.integration;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.material.service.MaterialReferenceGuard;
import com.bory.sales.domain.SalesOrder;
import com.bory.sales.domain.SalesOrderLine;
import com.bory.sales.mapper.SalesOrderLineMapper;
import com.bory.sales.mapper.SalesOrderMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 物料业务引用守卫（销售侧）：存在未完结销售订单行（草稿/已审核/部分发货）即阻断。
 * 已取消订单不阻断——历史单据可追溯，物料删除不应被历史数据永久锁死。
 *
 * @author bory
 * @date 2026-12-12
 */
@Component
public class SalesMaterialReferenceGuard implements MaterialReferenceGuard
{
    /** 未完结销售单状态 */
    private static final Set<String> OPEN_SO_STATUS = Set.of("DRAFT", "APPROVED", "PARTIAL_DELIVERED");

    @Autowired
    private SalesOrderLineMapper lineMapper;

    @Autowired
    private SalesOrderMapper orderMapper;

    @Override
    public String blockingReason(Collection<Long> materialIds)
    {
        if (materialIds == null || materialIds.isEmpty())
        {
            return null;
        }
        List<SalesOrderLine> lines = lineMapper.selectList(new LambdaQueryWrapper<SalesOrderLine>()
                .select(SalesOrderLine::getOrderId)
                .in(SalesOrderLine::getMaterialId, materialIds));
        if (lines == null || lines.isEmpty())
        {
            return null;
        }
        Set<Long> orderIds = lines.stream()
                .map(SalesOrderLine::getOrderId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (orderIds.isEmpty())
        {
            return null;
        }
        Long count = orderMapper.selectCount(new LambdaQueryWrapper<SalesOrder>()
                .in(SalesOrder::getId, orderIds)
                .in(SalesOrder::getOrderStatus, OPEN_SO_STATUS));
        return count != null && count > 0 ? "存在未完结销售订单" : null;
    }
}
