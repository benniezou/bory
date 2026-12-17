package com.bory.web.controller.gad.report;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.report.subscribe.constants.ReportSubscriptionDeliveryPermissions;
import com.bory.gad.report.subscribe.dto.ReportSubscriptionDeliveryActionRequest;
import com.bory.gad.report.subscribe.dto.ReportSubscriptionDeliveryCreateRequest;
import com.bory.gad.report.subscribe.dto.ReportSubscriptionDeliveryQuery;
import com.bory.gad.report.subscribe.service.IReportSubscriptionDeliveryService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 报表订阅发送记录接口（GAD-11 批次9B）：列表、详情、创建、发送、完成、失败。 */
@RestController
@RequestMapping("/gad/report/subscription-delivery")
public class ReportSubscriptionDeliveryController extends BaseController {

    private final IReportSubscriptionDeliveryService deliveryService;

    public ReportSubscriptionDeliveryController(
            IReportSubscriptionDeliveryService deliveryService) {
        this.deliveryService = deliveryService;
    }

    @PreAuthorize("@ss.hasPermi('" + ReportSubscriptionDeliveryPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ReportSubscriptionDeliveryQuery query) {
        return getDataTable(deliveryService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportSubscriptionDeliveryPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(deliveryService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportSubscriptionDeliveryPermissions.ADD + "')")
    @Log(title = "报表订阅发送记录创建", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ReportSubscriptionDeliveryCreateRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(deliveryService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportSubscriptionDeliveryPermissions.SEND + "')")
    @Log(title = "报表订阅发送", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/send")
    public AjaxResult send(@PathVariable("id") Long id,
                           @RequestParam(value = "companyId", required = false) Long companyId,
                           @RequestParam(value = "reason", required = false) String reason,
                           @RequestBody(required = false)
                           ReportSubscriptionDeliveryActionRequest request,
                           @RequestHeader(value = "Idempotency-Key", required = false)
                           String idempotencyKey) {
        deliveryService.send(companyId, id, mergeAction(companyId, reason, request),
                idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ReportSubscriptionDeliveryPermissions.COMPLETE + "')")
    @Log(title = "报表订阅发送完成", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/complete")
    public AjaxResult complete(@PathVariable("id") Long id,
                               @RequestParam(value = "companyId", required = false) Long companyId,
                               @RequestParam(value = "reason", required = false) String reason,
                               @RequestBody(required = false)
                               ReportSubscriptionDeliveryActionRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        deliveryService.complete(companyId, id, mergeAction(companyId, reason, request),
                idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ReportSubscriptionDeliveryPermissions.FAIL + "')")
    @Log(title = "报表订阅发送失败", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/fail")
    public AjaxResult fail(@PathVariable("id") Long id,
                           @RequestParam(value = "companyId", required = false) Long companyId,
                           @RequestParam(value = "errorMessage", required = false)
                           String errorMessage,
                           @RequestParam(value = "reason", required = false) String reason,
                           @RequestBody(required = false)
                           ReportSubscriptionDeliveryActionRequest request,
                           @RequestHeader(value = "Idempotency-Key", required = false)
                           String idempotencyKey) {
        ReportSubscriptionDeliveryActionRequest actionRequest = mergeAction(companyId, reason,
                request);
        if (StringUtils.hasText(errorMessage)
                && !StringUtils.hasText(actionRequest.getErrorMessage())) {
            actionRequest.setErrorMessage(errorMessage);
        }
        deliveryService.fail(companyId, id, actionRequest, idempotencyKey);
        return AjaxResult.success();
    }

    private static ReportSubscriptionDeliveryActionRequest mergeAction(Long companyId,
                                                                       String reason,
                                                                       ReportSubscriptionDeliveryActionRequest request) {
        ReportSubscriptionDeliveryActionRequest actionRequest = request == null
                ? new ReportSubscriptionDeliveryActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        return actionRequest;
    }
}
