package com.bory.web.controller.inv.operation;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.inventory.domain.StockReceipt;
import com.bory.inventory.domain.dto.ReceiptPostRequest;
import com.bory.inventory.service.IStockReceiptService;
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
 * 仓库入库单Controller
 * <p>
 * 只做生产/退料/其他三类入库；采购入库由采购收货单直接写台账，不在本接口产生单据。
 * 状态流转：草稿 → 提交 → 审核 → 过账，作废只对未过账单据开放。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@RestController
@RequestMapping("/inv/receipt")
public class InventoryReceiptController extends BaseController
{
    @Autowired
    private IStockReceiptService stockReceiptService;

    /**
     * 入库单分页列表
     */
    @PreAuthorize("@ss.hasPermi('inventory:receipt:list')")
    @GetMapping("/list")
    public TableDataInfo list(StockReceipt receipt)
    {
        return getDataTable(stockReceiptService.selectReceiptPage(startPage(), receipt));
    }

    /**
     * 入库单详情（含明细行）
     */
    @PreAuthorize("@ss.hasPermi('inventory:receipt:list')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(stockReceiptService.selectReceiptById(id));
    }

    /**
     * 新建草稿入库单（单号由编码中心 STOCK_RECEIPT 发放）
     */
    @PreAuthorize("@ss.hasPermi('inventory:receipt:add')")
    @Log(title = "仓库入库", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody StockReceipt receipt)
    {
        return success(stockReceiptService.createReceipt(receipt, getUsername()));
    }

    /**
     * 修改草稿入库单（明细整单替换）
     */
    @PreAuthorize("@ss.hasPermi('inventory:receipt:edit')")
    @Log(title = "仓库入库", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody StockReceipt receipt)
    {
        stockReceiptService.updateReceipt(receipt, getUsername());
        return success();
    }

    /**
     * 保存前校验：返回 errors/warnings，不落库
     * <p>预检接口不挂 bean {@code @Valid}：缺字段时仍由服务层聚合返回全部 errors/warnings，
     * 挂 bean 校验会在进入服务前短路成单条消息、丢失结构化结果。</p>
     */
    @PreAuthorize("@ss.hasPermi('inventory:receipt:list')")
    @PostMapping("/validate")
    public AjaxResult validate(@RequestBody StockReceipt receipt)
    {
        return success(stockReceiptService.validateReceipt(receipt));
    }

    /**
     * 提交审核
     */
    @PreAuthorize("@ss.hasPermi('inventory:receipt:submit')")
    @Log(title = "仓库入库", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable Long id)
    {
        stockReceiptService.submitReceipt(id, getUsername());
        return success();
    }

    /**
     * 审核通过
     */
    @PreAuthorize("@ss.hasPermi('inventory:receipt:audit')")
    @Log(title = "仓库入库", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/audit")
    public AjaxResult audit(@PathVariable Long id)
    {
        stockReceiptService.auditReceipt(id, getUsername());
        return success();
    }

    /**
     * 过账：写入批次/余额/流水，requestId 保证网络重试不重复加库存
     */
    @PreAuthorize("@ss.hasPermi('inventory:receipt:post')")
    @Log(title = "仓库入库", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/post")
    public AjaxResult post(@PathVariable Long id, @RequestBody(required = false) @Valid ReceiptPostRequest postRequest)
    {
        int written = stockReceiptService.postReceipt(id, postRequest, getUsername());
        return AjaxResult.success("过账成功", written);
    }

    /**
     * 作废入库单（已过账拒绝，需走红冲）
     */
    @PreAuthorize("@ss.hasPermi('inventory:receipt:cancel')")
    @Log(title = "仓库入库", businessType = BusinessType.UPDATE)
    @PutMapping("/cancel/{id}")
    public AjaxResult cancel(@PathVariable Long id)
    {
        return toAjax(stockReceiptService.cancelReceipt(id, getUsername()));
    }

    /**
     * 红冲已过账入库单：按原入库流水写红字 OUT 回退库存，主档置 REVERSED；
     * 引擎幂等键保证重放不产生第二笔红字。权限复用作废权限域，不新增菜单/权限
     */
    @PreAuthorize("@ss.hasPermi('inventory:receipt:cancel')")
    @Log(title = "仓库入库", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/reverse")
    public AjaxResult reverse(@PathVariable Long id)
    {
        int written = stockReceiptService.reverseReceipt(id, getUsername());
        return AjaxResult.success("红冲成功", written);
    }
}
