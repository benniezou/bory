package com.bory.web.controller.gad.supply;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.dto.PurchaseOrderLinkQuery;
import com.bory.gad.purchase.dto.PurchaseOrderLinkUpsertRequest;
import com.bory.gad.purchase.service.PurchaseOrderLinkService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 采购申请行与采购订单行关联接口（GAD-02.2.7）。
 */
@RestController
@RequestMapping("/gad/supply/order-link")
public class SupplyOrderLinkController extends BaseController {

    private final PurchaseOrderLinkService linkService;

    public SupplyOrderLinkController(PurchaseOrderLinkService linkService) {
        this.linkService = linkService;
    }

    // ------------------------------------------------------------ 查询

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ORDER_LINK_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(PurchaseOrderLinkQuery query) {
        return getDataTable(linkService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ORDER_LINK_VIEW + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(linkService.detail(companyId, id));
    }

    // ------------------------------------------------------------ 关联维护

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ORDER_LINK_ADD + "')")
    @Log(title = "采购订单关联新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody PurchaseOrderLinkUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(linkService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.ORDER_LINK_REMOVE + "')")
    @Log(title = "采购订单关联移除", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        linkService.remove(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }
}
