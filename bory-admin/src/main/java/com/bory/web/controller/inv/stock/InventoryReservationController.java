package com.bory.web.controller.inv.stock;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.inventory.domain.InventoryReservation;
import com.bory.inventory.domain.dto.ReserveCommand;
import com.bory.inventory.service.IInventoryReservationService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 库存预占Controller
 * <p>
 * 预占锁定余额行 reserved_qty（可用量同步减少）；释放退回可用量。
 * 出库单可在明细行指定 reservationId，过账时自动核销。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@RestController
@RequestMapping("/inv/reservation")
public class InventoryReservationController extends BaseController
{
    @Autowired
    private IInventoryReservationService inventoryReservationService;

    /**
     * 预占分页列表（单号/来源单号/物料/仓库/状态过滤）
     */
    @PreAuthorize("@ss.hasPermi('inventory:reservation:list')")
    @GetMapping("/list")
    public TableDataInfo list(InventoryReservation reservation)
    {
        return getDataTable(inventoryReservationService.selectReservationPage(startPage(), reservation));
    }

    /**
     * 建立预占（单号由编码中心 STOCK_RESERVATION 发放）
     */
    @PreAuthorize("@ss.hasPermi('inventory:reservation:add')")
    @Log(title = "库存预占", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody ReserveCommand command)
    {
        return success(inventoryReservationService.reserve(command, getUsername()));
    }

    /**
     * 释放预占：退还可预占数量
     */
    @PreAuthorize("@ss.hasPermi('inventory:reservation:release')")
    @Log(title = "库存预占", businessType = BusinessType.UPDATE)
    @PutMapping("/release/{id}")
    public AjaxResult release(@PathVariable Long id)
    {
        inventoryReservationService.release(id, getUsername());
        return success();
    }
}
