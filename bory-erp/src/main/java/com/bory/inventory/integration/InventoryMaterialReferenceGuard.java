package com.bory.inventory.integration;

import java.math.BigDecimal;
import java.util.Collection;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.mapper.InventoryBalanceMapper;
import com.bory.material.service.MaterialReferenceGuard;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 物料业务引用守卫（库存侧）：存在非零库存余额即阻断删除/单位变更。
 * 零数量余额行不阻断——没有实物在账，删除物料不会造成账实不符。
 *
 * @author bory
 * @date 2026-12-12
 */
@Component
public class InventoryMaterialReferenceGuard implements MaterialReferenceGuard
{
    @Autowired
    private InventoryBalanceMapper balanceMapper;

    @Override
    public String blockingReason(Collection<Long> materialIds)
    {
        if (materialIds == null || materialIds.isEmpty())
        {
            return null;
        }
        Long count = balanceMapper.selectCount(new LambdaQueryWrapper<InventoryBalance>()
                .in(InventoryBalance::getMaterialId, materialIds)
                .ne(InventoryBalance::getOnHandQty, BigDecimal.ZERO));
        return count != null && count > 0 ? "存在非零库存余额" : null;
    }
}
