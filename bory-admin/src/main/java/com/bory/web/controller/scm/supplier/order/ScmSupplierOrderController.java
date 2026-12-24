package com.bory.web.controller.scm.supplier.order;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.scm.supplier.order.dto.ScmSupplierOrderDtos;
import com.bory.scm.supplier.order.service.IScmSupplierOrderService;

import jakarta.validation.Valid;

/**
 * SCM G13 供应商采购订单协同接口。
 */
@RestController
@RequestMapping("/scm/supplier/order")
public class ScmSupplierOrderController extends BaseController
{
    private final IScmSupplierOrderService orderService;

    public ScmSupplierOrderController(IScmSupplierOrderService orderService)
    {
        this.orderService = orderService;
    }

    @PreAuthorize("@ss.hasPermi('supplier:order:list')")
    @GetMapping("/list")
    public TableDataInfo list(ScmSupplierOrderDtos.OrderQuery query)
    {
        return getDataTable(orderService.pageOrders(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:order:query')")
    @GetMapping("/{orderId}")
    public AjaxResult get(@PathVariable Long orderId)
    {
        return success(orderService.orderDetail(orderId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:order:sync')")
    @RepeatSubmit(interval = 5000, message = "订单协同正在同步，请勿重复提交")
    @Log(title = "SCM供应商订单协同", businessType = BusinessType.UPDATE)
    @PostMapping("/sync")
    public AjaxResult sync(@Valid @RequestBody ScmSupplierOrderDtos.OrderSyncRequest request)
    {
        return success(orderService.syncOrder(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:order:confirm')")
    @RepeatSubmit(interval = 5000, message = "订单确认正在提交，请勿重复提交")
    @Log(title = "SCM供应商订单确认", businessType = BusinessType.INSERT)
    @PostMapping("/{orderId}/confirmation")
    public AjaxResult addConfirmation(@PathVariable Long orderId,
            @Valid @RequestBody ScmSupplierOrderDtos.ConfirmationCreateRequest request)
    {
        return success(orderService.createConfirmation(orderId, request));
    }

    @PreAuthorize("@ss.hasPermi('supplier:order:review')")
    @RepeatSubmit(interval = 5000, message = "订单确认正在审核，请勿重复提交")
    @Log(title = "SCM供应商订单确认", businessType = BusinessType.UPDATE)
    @PostMapping("/confirmation/{confirmationId}/review")
    public AjaxResult reviewConfirmation(@PathVariable Long confirmationId,
            @Valid @RequestBody ScmSupplierOrderDtos.ConfirmationReviewRequest request)
    {
        return success(orderService.reviewConfirmation(confirmationId, request, getUserId()));
    }
}
