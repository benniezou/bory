package com.bory.purchase.service.support;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.material.service.MaterialReferenceGuard;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.purchase.domain.PurchaseOrderItem;
import com.bory.purchase.mapper.PurchaseOrderItemMapper;
import com.bory.purchase.mapper.PurchaseOrderMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 物料业务引用守卫（采购侧）：存在未完结采购订单行（待执行/部分到货）即阻断。
 * 已完成/已关闭订单不阻断——历史单据可追溯，物料删除不应被历史数据永久锁死。
 *
 * @author bory
 * @date 2026-12-12
 */
@Component
public class PurchaseMaterialReferenceGuard implements MaterialReferenceGuard
{
    /** 未完结采购单状态：0 待执行、1 部分到货 */
    private static final Set<String> OPEN_PO_STATUS = Set.of("0", "1");

    @Autowired
    private PurchaseOrderItemMapper itemMapper;

    @Autowired
    private PurchaseOrderMapper orderMapper;

    @Override
    public String blockingReason(Collection<Long> materialIds)
    {
        if (materialIds == null || materialIds.isEmpty())
        {
            return null;
        }
        List<PurchaseOrderItem> items = itemMapper.selectList(new LambdaQueryWrapper<PurchaseOrderItem>()
                .select(PurchaseOrderItem::getPoId)
                .in(PurchaseOrderItem::getMaterialId, materialIds));
        if (items == null || items.isEmpty())
        {
            return null;
        }
        Set<Long> poIds = items.stream()
                .map(PurchaseOrderItem::getPoId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (poIds.isEmpty())
        {
            return null;
        }
        Long count = orderMapper.selectCount(new LambdaQueryWrapper<PurchaseOrder>()
                .in(PurchaseOrder::getId, poIds)
                .in(PurchaseOrder::getPoStatus, OPEN_PO_STATUS));
        return count != null && count > 0 ? "存在未完结采购订单" : null;
    }
}
