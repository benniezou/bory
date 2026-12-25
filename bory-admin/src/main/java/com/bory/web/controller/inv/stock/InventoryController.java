package com.bory.web.controller.inv.stock;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.inventory.domain.dto.StockQueryRequest;
import com.bory.inventory.service.IInventoryQueryService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 库存查询Controller（工作台 + 即时库存 + 流水）
 * <p>
 * 仓库/库区/库位的下拉不走本控制器，复用 bory-gad 的统一地点选择器
 * GET /site/selectable?usageCode=WAREHOUSE|ZONE|BIN&parentId=…。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@RestController
@RequestMapping("/inv")
public class InventoryController extends BaseController
{
    @Autowired
    private IInventoryQueryService inventoryQueryService;

    /**
     * 工作台汇总：SKU 数、在库/可用/待检等数量与到期待检预警
     */
    @PreAuthorize("@ss.hasPermi('inventory:dashboard:view')")
    @GetMapping("/dashboard/summary")
    public AjaxResult dashboardSummary()
    {
        return success(inventoryQueryService.getDashboardSummary());
    }

    /**
     * 工作台待办：未过账入库单
     */
    @PreAuthorize("@ss.hasPermi('inventory:dashboard:view')")
    @GetMapping("/dashboard/todo")
    public AjaxResult dashboardTodo()
    {
        return success(inventoryQueryService.getDashboardTodos());
    }

    /**
     * 即时库存分页（物料/仓库/库区/库位/批次/状态多维过滤）
     */
    @PreAuthorize("@ss.hasPermi('inventory:stock:list')")
    @GetMapping("/stock/page")
    public TableDataInfo stockPage(StockQueryRequest request)
    {
        return getDataTable(inventoryQueryService.pageStockBalance(request));
    }

    /**
     * 库存详情：余额 + 批次档案 + 流水
     */
    @PreAuthorize("@ss.hasPermi('inventory:stock:list')")
    @GetMapping("/stock/{id}")
    public AjaxResult stockDetail(@PathVariable Long id)
    {
        return success(inventoryQueryService.getStockDetail(id));
    }

    /**
     * 某余额行的库存流水
     */
    @PreAuthorize("@ss.hasPermi('inventory:stock:list')")
    @GetMapping("/stock/{id}/transactions")
    public AjaxResult stockTransactions(@PathVariable Long id)
    {
        return success(inventoryQueryService.listStockTransactions(id));
    }

    /**
     * 批次下拉选项
     */
    @PreAuthorize("@ss.hasPermi('inventory:stock:list')")
    @GetMapping("/lot/options")
    public AjaxResult lotOptions(@RequestParam(required = false) Long materialId,
                                 @RequestParam(required = false) String lotNo)
    {
        return success(inventoryQueryService.listLotOptions(materialId, lotNo));
    }
}
