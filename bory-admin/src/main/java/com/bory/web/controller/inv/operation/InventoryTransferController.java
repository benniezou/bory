package com.bory.web.controller.inv.operation;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.inventory.domain.InventoryTransfer;
import com.bory.inventory.service.IInventoryTransferService;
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
 * 库存调拨Controller
 * <p>
 * 跨仓调拨与同仓移库共用；过账在同一事务内完成调出/调入，调出不足整单拒绝。
 * 状态流转：草稿 → 已完成 / 已作废。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@RestController
@RequestMapping("/inv/transfer")
public class InventoryTransferController extends BaseController
{
    @Autowired
    private IInventoryTransferService inventoryTransferService;

    /**
     * 调拨单分页列表
     */
    @PreAuthorize("@ss.hasPermi('inventory:transfer:list')")
    @GetMapping("/list")
    public TableDataInfo list(InventoryTransfer transfer)
    {
        return getDataTable(inventoryTransferService.selectTransferPage(startPage(), transfer));
    }

    /**
     * 调拨单详情（含明细行）
     */
    @PreAuthorize("@ss.hasPermi('inventory:transfer:list')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(inventoryTransferService.selectTransferById(id));
    }

    /**
     * 新建草稿调拨单（单号由编码中心 STOCK_TRANSFER 发放）
     */
    @PreAuthorize("@ss.hasPermi('inventory:transfer:add')")
    @Log(title = "库存调拨", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody InventoryTransfer transfer)
    {
        return success(inventoryTransferService.createTransfer(transfer, getUsername()));
    }

    /**
     * 修改草稿调拨单（明细整单替换）
     */
    @PreAuthorize("@ss.hasPermi('inventory:transfer:add')")
    @Log(title = "库存调拨", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody InventoryTransfer transfer)
    {
        inventoryTransferService.updateTransfer(transfer, getUsername());
        return success();
    }

    /**
     * 过账：同一事务写调出/调入两条流水，重复提交不重复调拨
     */
    @PreAuthorize("@ss.hasPermi('inventory:transfer:post')")
    @Log(title = "库存调拨", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/post")
    public AjaxResult post(@PathVariable Long id)
    {
        int written = inventoryTransferService.postTransfer(id, getUsername());
        return AjaxResult.success("过账成功", written);
    }

    /**
     * 作废调拨单（仅草稿可作废）
     */
    @PreAuthorize("@ss.hasPermi('inventory:transfer:cancel')")
    @Log(title = "库存调拨", businessType = BusinessType.UPDATE)
    @PutMapping("/cancel/{id}")
    public AjaxResult cancel(@PathVariable Long id)
    {
        return toAjax(inventoryTransferService.cancelTransfer(id, getUsername()));
    }
}
