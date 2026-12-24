package com.bory.web.controller.purchase.order;

import java.time.LocalDate;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.purchase.service.IPurchaseStatsReportService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 采购统计报表Controller（BORY-12-0149 首批三指标，只读聚合，不建快照表）
 * <p>
 * 权限复用既有采购查询权限点，未新增 sys_menu perms；前端页面与专用
 * purchase:stats:* 权限点属需批准的库变更，随留档提交主会话裁定。
 *
 * @author bory
 * @date 2026-12-10
 */
@RestController
@RequestMapping("/purchase/stats")
public class PurchaseStatsController extends BaseController
{
    @Autowired
    private IPurchaseStatsReportService purchaseStatsReportService;

    /**
     * 金额趋势：已生效订单下单金额与已入库收货金额按日/月归期
     */
    @PreAuthorize("@ss.hasAnyPermi('purchase:order:list,purchase:receipt:list')")
    @GetMapping("/amount-trend")
    public AjaxResult amountTrend(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate beginDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) String granularity,
            @RequestParam(required = false) Long supplierId)
    {
        return success(purchaseStatsReportService.amountTrend(beginDate, endDate, granularity, supplierId));
    }

    /**
     * 交付及时率：已生效订单行按要求交期归期，及时/迟交/超期分桶与比率
     */
    @PreAuthorize("@ss.hasPermi('purchase:order:list')")
    @GetMapping("/delivery-on-time")
    public AjaxResult deliveryOnTime(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate beginDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) String granularity,
            @RequestParam(required = false) Long supplierId)
    {
        return success(purchaseStatsReportService.deliveryOnTime(beginDate, endDate, granularity, supplierId));
    }

    /**
     * 价格变化：供应商 ACTIVE 价格序列按月环比（仅输出发生调价的期间）
     */
    @PreAuthorize("@ss.hasPermi('purchase:price:list')")
    @GetMapping("/price-change")
    public AjaxResult priceChange(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate beginDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) String materialCode)
    {
        return success(purchaseStatsReportService.priceChange(beginDate, endDate, supplierId, materialCode));
    }
}
