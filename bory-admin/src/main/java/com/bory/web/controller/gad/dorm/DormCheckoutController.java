package com.bory.web.controller.gad.dorm;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.dorm.residence.constants.DormCheckoutPermissions;
import com.bory.gad.dorm.residence.dto.DormCheckoutActionRequest;
import com.bory.gad.dorm.residence.dto.DormCheckoutConfirmRequest;
import com.bory.gad.dorm.residence.dto.DormCheckoutQuery;
import com.bory.gad.dorm.residence.dto.DormCheckoutUpsertRequest;
import com.bory.gad.dorm.residence.service.IDormCheckoutService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 退宿接口（GAD-06 批次6B）：草稿维护、提交、人工确认、取消、完成退宿（闭环守卫）。
 */
@RestController
@RequestMapping("/gad/dorm/checkout")
public class DormCheckoutController extends BaseController {

    private final IDormCheckoutService checkoutService;

    public DormCheckoutController(IDormCheckoutService checkoutService) {
        this.checkoutService = checkoutService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormCheckoutPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormCheckoutQuery query) {
        return getDataTable(checkoutService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormCheckoutPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(checkoutService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + DormCheckoutPermissions.ADD + "')")
    @Log(title = "退宿申请新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody DormCheckoutUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(checkoutService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + DormCheckoutPermissions.EDIT + "')")
    @Log(title = "退宿申请修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody DormCheckoutUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        checkoutService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormCheckoutPermissions.SUBMIT + "')")
    @Log(title = "退宿申请提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        checkoutService.submit(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormCheckoutPermissions.CONFIRM + "')")
    @Log(title = "退宿申请确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestBody(required = false) DormCheckoutConfirmRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        DormCheckoutConfirmRequest confirmRequest = request == null
                ? new DormCheckoutConfirmRequest() : request;
        if (companyId != null && confirmRequest.getCompanyId() == null) {
            confirmRequest.setCompanyId(companyId);
        }
        checkoutService.confirm(companyId, id, confirmRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormCheckoutPermissions.CANCEL + "')")
    @Log(title = "退宿申请取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) DormCheckoutActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        DormCheckoutActionRequest actionRequest = request == null
                ? new DormCheckoutActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        checkoutService.cancel(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + DormCheckoutPermissions.COMPLETE + "')")
    @Log(title = "退宿完成", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/complete")
    public AjaxResult complete(@PathVariable("id") Long id,
                               @RequestParam(value = "companyId", required = false) Long companyId,
                               @RequestParam(value = "reason", required = false) String reason,
                               @RequestBody(required = false) DormCheckoutActionRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        DormCheckoutActionRequest actionRequest = request == null
                ? new DormCheckoutActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        checkoutService.complete(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
