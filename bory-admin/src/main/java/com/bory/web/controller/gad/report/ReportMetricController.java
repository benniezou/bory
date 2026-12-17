package com.bory.web.controller.gad.report;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.report.catalog.constants.ReportMetricPermissions;
import com.bory.gad.report.catalog.dto.ReportMetricQuery;
import com.bory.gad.report.catalog.dto.ReportMetricStatusRequest;
import com.bory.gad.report.catalog.dto.ReportMetricUpsertRequest;
import com.bory.gad.report.catalog.service.IReportMetricService;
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

/** 报表指标接口（GAD-11 批次9A）：列表、详情、新增、修改、状态流转。 */
@RestController
@RequestMapping("/gad/report/metric")
public class ReportMetricController extends BaseController {

    private final IReportMetricService metricService;

    public ReportMetricController(IReportMetricService metricService) {
        this.metricService = metricService;
    }

    @PreAuthorize("@ss.hasPermi('" + ReportMetricPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ReportMetricQuery query) {
        return getDataTable(metricService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportMetricPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(metricService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportMetricPermissions.ADD + "')")
    @Log(title = "报表指标新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ReportMetricUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(metricService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportMetricPermissions.EDIT + "')")
    @Log(title = "报表指标修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ReportMetricUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        metricService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ReportMetricPermissions.STATUS + "')")
    @Log(title = "报表指标状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestParam(value = "status", required = false) String status,
                                   @RequestParam(value = "reason", required = false) String reason,
                                   @RequestBody(required = false) ReportMetricStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        ReportMetricStatusRequest statusRequest = request == null
                ? new ReportMetricStatusRequest() : request;
        if (companyId != null && statusRequest.getCompanyId() == null) {
            statusRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(status) && !StringUtils.hasText(statusRequest.getStatus())) {
            statusRequest.setStatus(status);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(statusRequest.getReason())) {
            statusRequest.setReason(reason);
        }
        metricService.changeStatus(companyId, id, statusRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
