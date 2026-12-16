package com.bory.mes.production.integration;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.mes.production.domain.ProductionOrder;
import com.bory.mes.production.domain.ProductionOrderMaterial;
import com.bory.mes.production.domain.ProductionWorkReport;
import com.bory.mes.production.mapper.ProductionOrderMapper;
import com.bory.mes.production.mapper.ProductionOrderMaterialMapper;
import com.bory.mes.production.mapper.ProductionWorkReportMapper;
import com.bory.gad.site.service.SiteReferenceGuard;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 地点业务引用守卫（生产侧）：工单车间/目标仓库库区库位、用料发料仓、报工工位任一命中即阻断。
 * 不限单据状态——生产履历是追溯链，任何状态的行都视为有效引用。
 *
 * @author bory
 * @date 2026-12-12
 */
@Component
public class ProductionSiteReferenceGuard implements SiteReferenceGuard
{
    @Autowired
    private ProductionOrderMapper orderMapper;

    @Autowired
    private ProductionOrderMaterialMapper materialMapper;

    @Autowired
    private ProductionWorkReportMapper reportMapper;

    @Override
    public String blockingReason(Long siteId)
    {
        if (siteId == null)
        {
            return null;
        }
        Long orderCount = orderMapper.selectCount(new LambdaQueryWrapper<ProductionOrder>()
                .and(w -> w.eq(ProductionOrder::getWorkshopSiteId, siteId)
                        .or().eq(ProductionOrder::getTargetWarehouseSiteId, siteId)
                        .or().eq(ProductionOrder::getTargetZoneSiteId, siteId)
                        .or().eq(ProductionOrder::getTargetLocationSiteId, siteId)));
        if (orderCount != null && orderCount > 0)
        {
            return "生产工单站点引用（车间/目标仓库/库区/库位）";
        }
        Long materialCount = materialMapper.selectCount(new LambdaQueryWrapper<ProductionOrderMaterial>()
                .eq(ProductionOrderMaterial::getIssueWarehouseSiteId, siteId));
        if (materialCount != null && materialCount > 0)
        {
            return "生产工单用料发料仓引用";
        }
        Long reportCount = reportMapper.selectCount(new LambdaQueryWrapper<ProductionWorkReport>()
                .eq(ProductionWorkReport::getWorkstationSiteId, siteId));
        return reportCount != null && reportCount > 0 ? "生产报工工位引用" : null;
    }
}
