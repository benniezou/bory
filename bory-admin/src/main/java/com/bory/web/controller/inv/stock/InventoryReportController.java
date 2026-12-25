package com.bory.web.controller.inv.stock;

import java.time.LocalDate;
import com.bory.common.annotation.RateLimiter;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.LimitType;
import com.bory.inventory.service.IStockMovementReportService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 存货报表Controller（一期只读，不建快照表）
 *
 * @author bory
 * @date 2026-12-11
 */
@RestController
@RequestMapping("/inv/report")
public class InventoryReportController extends BaseController
{
    @Autowired
    private IStockMovementReportService stockMovementReportService;

    /**
     * 存货收发存：期初 + 收入/发出 = 结存，按物料汇总
     */
    @PreAuthorize("@ss.hasPermi('inventory:stock:list')")
    @RateLimiter(time = 60, count = 30, limitType = LimitType.IP)
    @GetMapping("/stock-movement")
    public AjaxResult stockMovement(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate beginDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) Long warehouseSiteId,
            @RequestParam(required = false) String materialCode)
    {
        return success(stockMovementReportService.stockMovement(
                beginDate, endDate, warehouseSiteId, materialCode));
    }
}
