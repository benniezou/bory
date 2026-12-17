package com.bory.web.controller.gad.report;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.report.subscribe.constants.ReportSubscriptionPermissions;
import com.bory.gad.report.subscribe.dto.ReportSubscriptionQuery;
import com.bory.gad.report.subscribe.dto.ReportSubscriptionStatusRequest;
import com.bory.gad.report.subscribe.dto.ReportSubscriptionUpsertRequest;
import com.bory.gad.report.subscribe.service.IReportSubscriptionService;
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

/** 报表订阅接口（GAD-11 批次9B）：列表、详情、新增、修改、状态变更。 */
@RestController
@RequestMapping("/gad/report/subscription")
public class ReportSubscriptionController extends BaseController {

    private final IReportSubscriptionService subscriptionService;

    public ReportSubscriptionController(IReportSubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    @PreAuthorize("@ss.hasPermi('" + ReportSubscriptionPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ReportSubscriptionQuery query) {
        return getDataTable(subscriptionService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportSubscriptionPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(subscriptionService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportSubscriptionPermissions.ADD + "')")
    @Log(title = "报表订阅新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ReportSubscriptionUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(subscriptionService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportSubscriptionPermissions.EDIT + "')")
    @Log(title = "报表订阅修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ReportSubscriptionUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        subscriptionService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ReportSubscriptionPermissions.STATUS + "')")
    @Log(title = "报表订阅状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestParam(value = "status", required = false) String status,
                                   @RequestParam(value = "reason", required = false) String reason,
                                   @RequestBody(required = false)
                                   ReportSubscriptionStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        ReportSubscriptionStatusRequest statusRequest = request == null
                ? new ReportSubscriptionStatusRequest() : request;
        if (companyId != null && statusRequest.getCompanyId() == null) {
            statusRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(status) && !StringUtils.hasText(statusRequest.getStatus())) {
            statusRequest.setStatus(status);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(statusRequest.getReason())) {
            statusRequest.setReason(reason);
        }
        subscriptionService.changeStatus(companyId, id, statusRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
