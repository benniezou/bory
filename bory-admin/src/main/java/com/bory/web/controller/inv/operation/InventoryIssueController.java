package com.bory.web.controller.inv.operation;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.inventory.domain.InventoryIssue;
import com.bory.inventory.service.IInventoryIssueService;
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
 * 仓库出库单Controller
 * <p>
 * 承接生产领料、销售出库、其他出库；保存只落单据，过账时才扣减库存并写台账。
 * 状态流转：草稿 → 已过账 / 已作废；已过账不允许作废。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@RestController
@RequestMapping("/inv/issue")
public class InventoryIssueController extends BaseController
{
    @Autowired
    private IInventoryIssueService inventoryIssueService;

    /**
     * 出库单分页列表
     */
    @PreAuthorize("@ss.hasPermi('inventory:issue:list')")
    @GetMapping("/list")
    public TableDataInfo list(InventoryIssue issue)
    {
        return getDataTable(inventoryIssueService.selectIssuePage(startPage(), issue));
    }

    /**
     * 出库单详情（含明细行）
     */
    @PreAuthorize("@ss.hasPermi('inventory:issue:list')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(inventoryIssueService.selectIssueById(id));
    }

    /**
     * 新建草稿出库单（单号由编码中心 STOCK_ISSUE 发放）
     */
    @PreAuthorize("@ss.hasPermi('inventory:issue:add')")
    @Log(title = "仓库出库", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody InventoryIssue issue)
    {
        return success(inventoryIssueService.createIssue(issue, getUsername()));
    }

    /**
     * 修改草稿出库单（明细整单替换）
     */
    @PreAuthorize("@ss.hasPermi('inventory:issue:edit')")
    @Log(title = "仓库出库", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody InventoryIssue issue)
    {
        inventoryIssueService.updateIssue(issue, getUsername());
        return success();
    }

    /**
     * 过账：扣减库存并写台账，重复提交不重复扣减
     */
    @PreAuthorize("@ss.hasPermi('inventory:issue:post')")
    @Log(title = "仓库出库", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/post")
    public AjaxResult post(@PathVariable Long id)
    {
        int written = inventoryIssueService.postIssue(id, getUsername());
        return AjaxResult.success("过账成功", written);
    }

    /**
     * 红冲已过账出库单：库存红字回补、回补已核销预占、来源单据台账回写（BORY-12-0178）。
     * <p>复用作废权限 inventory:issue:cancel（同为单据撤销类写操作），不新增菜单/权限。</p>
     * <p>销售出库单不在此入口红冲：其发货单状态与订单已发量需由发货单红冲流程一并回退。</p>
     */
    @PreAuthorize("@ss.hasPermi('inventory:issue:cancel')")
    @Log(title = "仓库出库", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/reverse")
    public AjaxResult reverse(@PathVariable Long id)
    {
        int written = inventoryIssueService.reverseIssueFromInventory(id, getUsername());
        return AjaxResult.success("红冲成功", written);
    }

    /**
     * 作废出库单（仅草稿可作废）
     */
    @PreAuthorize("@ss.hasPermi('inventory:issue:cancel')")
    @Log(title = "仓库出库", businessType = BusinessType.UPDATE)
    @PutMapping("/cancel/{id}")
    public AjaxResult cancel(@PathVariable Long id)
    {
        return toAjax(inventoryIssueService.cancelIssue(id, getUsername()));
    }
}
