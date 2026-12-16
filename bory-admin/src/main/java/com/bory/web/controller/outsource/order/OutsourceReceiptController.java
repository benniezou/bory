package com.bory.web.controller.outsource.order;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.outsource.domain.OsReceipt;
import com.bory.outsource.domain.dto.OsReceiptSaveDTO;
import com.bory.outsource.service.IOutsourceReceiptService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 委外收货 Controller：本层只做权限、分页与操作人透传。
 *
 * @author bory
 * @date 2026-12-02
 */
@RestController
@RequestMapping("/outsource/receipts")
public class OutsourceReceiptController extends BaseController
{
    @Autowired
    private IOutsourceReceiptService receiptService;

    /**
     * 收货单分页列表
     */
    @PreAuthorize("@ss.hasPermi('outsource:receipt:list')")
    @GetMapping("/list")
    public TableDataInfo list(OsReceipt query)
    {
        return getDataTable(receiptService.selectReceiptPage(startPage(), query));
    }

    /**
     * 收货单详情（含判定入口）
     */
    @PreAuthorize("@ss.hasPermi('outsource:receipt:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(receiptService.selectReceiptDetail(id));
    }

    /**
     * 建单
     */
    @PreAuthorize("@ss.hasPermi('outsource:receipt:add')")
    @Log(title = "委外收货", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody OsReceiptSaveDTO dto)
    {
        return success(receiptService.saveReceipt(dto, getUsername()));
    }

    /**
     * 修改草稿
     */
    @PreAuthorize("@ss.hasPermi('outsource:receipt:edit')")
    @Log(title = "委外收货", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}")
    public AjaxResult edit(@PathVariable Long id, @Valid @RequestBody OsReceiptSaveDTO dto)
    {
        dto.setId(id);
        return success(receiptService.saveReceipt(dto, getUsername()));
    }

    /**
     * 删除草稿
     */
    @PreAuthorize("@ss.hasPermi('outsource:receipt:remove')")
    @Log(title = "委外收货", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        receiptService.removeReceipt(id, getUsername());
        return success();
    }

    /**
     * 确认报检/入库
     */
    @PreAuthorize("@ss.hasPermi('outsource:receipt:confirm')")
    @Log(title = "委外收货", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable Long id)
    {
        receiptService.confirmReceipt(id, getUsername());
        return success();
    }
}
