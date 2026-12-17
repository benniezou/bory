package com.bory.web.controller.gad.dorm;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.dorm.residence.constants.DormCheckoutItemPermissions;
import com.bory.gad.dorm.residence.dto.DormCheckoutItemCheckRequest;
import com.bory.gad.dorm.residence.dto.DormCheckoutItemQuery;
import com.bory.gad.dorm.residence.dto.DormCheckoutItemReplaceRequest;
import com.bory.gad.dorm.residence.service.IDormCheckoutItemService;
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
 * 退宿物品明细接口（GAD-06 批次6B）：列表（必传退宿申请ID）、详情、整单替换、删除、核对。
 */
@RestController
@RequestMapping("/gad/dorm/checkout-item")
public class DormCheckoutItemController extends BaseController {

    private final IDormCheckoutItemService checkoutItemService;

    public DormCheckoutItemController(IDormCheckoutItemService checkoutItemService) {
        this.checkoutItemService = checkoutItemService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormCheckoutItemPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormCheckoutItemQuery query) {
        return getDataTable(checkoutItemService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormCheckoutItemPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(checkoutItemService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + DormCheckoutItemPermissions.EDIT + "')")
    @Log(title = "退宿物品明细维护", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/replace")
    public AjaxResult replace(@RequestBody DormCheckoutItemReplaceRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        return AjaxResult.success(checkoutItemService.replace(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + DormCheckoutItemPermissions.DELETE + "')")
    @Log(title = "退宿物品明细删除", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{id}")
    public AjaxResult delete(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        checkoutItemService.delete(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormCheckoutItemPermissions.CHECK + "')")
    @Log(title = "退宿物品明细核对", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/check")
    public AjaxResult check(@PathVariable("id") Long id,
                            @RequestParam(value = "companyId", required = false) Long companyId,
                            @RequestBody(required = false) DormCheckoutItemCheckRequest request,
                            @RequestHeader(value = "Idempotency-Key", required = false)
                            String idempotencyKey) {
        DormCheckoutItemCheckRequest checkRequest = request == null
                ? new DormCheckoutItemCheckRequest() : request;
        if (companyId != null && checkRequest.getCompanyId() == null) {
            checkRequest.setCompanyId(companyId);
        }
        checkoutItemService.check(companyId, id, checkRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
