package com.bory.web.controller.inv.operation;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.inventory.domain.InventoryCount;
import com.bory.inventory.service.IInventoryCountService;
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
 * 库存盘点Controller
 * <p>
 * 创建时快照账面余额生成明细；录入实盘后过账，按差异写盘盈/盘亏流水。
 * 状态流转：草稿 → 已过账 / 已作废。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@RestController
@RequestMapping("/inv/count")
public class InventoryCountController extends BaseController
{
    @Autowired
    private IInventoryCountService inventoryCountService;

    /**
     * 盘点单分页列表
     */
    @PreAuthorize("@ss.hasPermi('inventory:count:list')")
    @GetMapping("/list")
    public TableDataInfo list(InventoryCount count)
    {
        return getDataTable(inventoryCountService.selectCountPage(startPage(), count));
    }

    /**
     * 盘点单详情（含明细行）
     */
    @PreAuthorize("@ss.hasPermi('inventory:count:list')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(inventoryCountService.selectCountById(id));
    }

    /**
     * 新建草稿盘点单：按仓库/库区快照账面余额
     */
    @PreAuthorize("@ss.hasPermi('inventory:count:add')")
    @Log(title = "库存盘点", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody InventoryCount count)
    {
        return success(inventoryCountService.createCount(count, getUsername()));
    }

    /**
     * 录入实盘数量（仅草稿可改）
     */
    @PreAuthorize("@ss.hasPermi('inventory:count:edit')")
    @Log(title = "库存盘点", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody InventoryCount count)
    {
        inventoryCountService.updateCount(count, getUsername());
        return success();
    }

    /**
     * 过账：按差异写盘盈/盘亏流水，重复提交不重复调账
     */
    @PreAuthorize("@ss.hasPermi('inventory:count:post')")
    @Log(title = "库存盘点", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/post")
    public AjaxResult post(@PathVariable Long id)
    {
        int written = inventoryCountService.postCount(id, getUsername());
        return AjaxResult.success("过账成功", written);
    }

    /**
     * 作废盘点单（仅草稿可作废）
     */
    @PreAuthorize("@ss.hasPermi('inventory:count:cancel')")
    @Log(title = "库存盘点", businessType = BusinessType.UPDATE)
    @PutMapping("/cancel/{id}")
    public AjaxResult cancel(@PathVariable Long id)
    {
        return toAjax(inventoryCountService.cancelCount(id, getUsername()));
    }
}
