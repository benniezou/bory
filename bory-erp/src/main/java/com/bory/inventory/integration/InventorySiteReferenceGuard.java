package com.bory.inventory.integration;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.mapper.InventoryBalanceMapper;
import com.bory.gad.site.service.SiteReferenceGuard;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 地点业务引用守卫（库存侧）：库存余额的仓库/库区/库位任一命中即阻断。
 * 数量为 0 的余额行同样阻断——余额行本身是后续业务的外键锚点。
 *
 * @author bory
 * @date 2026-12-12
 */
@Component
public class InventorySiteReferenceGuard implements SiteReferenceGuard
{
    @Autowired
    private InventoryBalanceMapper balanceMapper;

    @Override
    public String blockingReason(Long siteId)
    {
        if (siteId == null)
        {
            return null;
        }
        Long count = balanceMapper.selectCount(new LambdaQueryWrapper<InventoryBalance>()
                .and(w -> w.eq(InventoryBalance::getWarehouseSiteId, siteId)
                        .or().eq(InventoryBalance::getZoneSiteId, siteId)
                        .or().eq(InventoryBalance::getLocationSiteId, siteId)));
        return count != null && count > 0 ? "库存余额引用（仓库/库区/库位）" : null;
    }
}
