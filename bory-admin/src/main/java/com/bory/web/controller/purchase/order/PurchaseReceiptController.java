package com.bory.web.controller.purchase.order;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.purchase.domain.PurchaseReceipt;
import com.bory.purchase.service.IPurchaseReceiptService;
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
 * 采购收货Controller
 * <p>
 * 收货单没有「草稿/编辑」：新增即确认入库，同时回写订单行累计数量并刷新订单执行状态；
 * 作废会把数量原路扣回，订单已关闭时不允许作废。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@RestController
@RequestMapping("/purchase/receipt")
public class PurchaseReceiptController extends BaseController
{
    @Autowired
    private IPurchaseReceiptService purchaseReceiptService;

    /**
     * 查询采购收货单列表（分页）
     */
    @PreAuthorize("@ss.hasPermi('purchase:receipt:list')")
    @GetMapping("/list")
    public TableDataInfo list(PurchaseReceipt receipt)
    {
        return getDataTable(purchaseReceiptService.selectReceiptPage(startPage(), receipt));
    }

    /**
     * 获取采购收货单详情（含明细与物料展示字段）
     */
    @PreAuthorize("@ss.hasPermi('purchase:receipt:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(purchaseReceiptService.selectReceiptById(id));
    }

    /**
     * 收货确认：单号由编码中心发号，供应商取自订单，数量回写订单行。
     * 新增即确认入库，重复提交会生成双单，因此挂 @RepeatSubmit 拦截窗口内相同请求。
     */
    @PreAuthorize("@ss.hasPermi('purchase:receipt:add')")
    @Log(title = "采购收货", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "采购收货正在提交，请勿重复提交")
    @PostMapping
    public AjaxResult add(@Valid @RequestBody PurchaseReceipt receipt)
    {
        return success(purchaseReceiptService.createReceipt(receipt));
    }

    /**
     * 作废收货单（数量原路扣回）
     */
    @PreAuthorize("@ss.hasPermi('purchase:receipt:cancel')")
    @Log(title = "采购收货", businessType = BusinessType.UPDATE)
    @PutMapping("/cancel/{id}")
    public AjaxResult cancel(@PathVariable Long id)
    {
        return toAjax(purchaseReceiptService.cancelReceipt(id));
    }
}
