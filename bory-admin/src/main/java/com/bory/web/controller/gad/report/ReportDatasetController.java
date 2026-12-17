package com.bory.web.controller.gad.report;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.report.catalog.constants.ReportDatasetPermissions;
import com.bory.gad.report.catalog.dto.ReportDatasetQuery;
import com.bory.gad.report.catalog.dto.ReportDatasetStatusRequest;
import com.bory.gad.report.catalog.dto.ReportDatasetUpsertRequest;
import com.bory.gad.report.catalog.service.IReportDatasetService;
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

/** 报表数据集接口（GAD-11 批次9A）：列表、详情、新增、修改、状态流转。 */
@RestController
@RequestMapping("/gad/report/dataset")
public class ReportDatasetController extends BaseController {

    private final IReportDatasetService datasetService;

    public ReportDatasetController(IReportDatasetService datasetService) {
        this.datasetService = datasetService;
    }

    @PreAuthorize("@ss.hasPermi('" + ReportDatasetPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ReportDatasetQuery query) {
        return getDataTable(datasetService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportDatasetPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(datasetService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportDatasetPermissions.ADD + "')")
    @Log(title = "报表数据集新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ReportDatasetUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(datasetService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportDatasetPermissions.EDIT + "')")
    @Log(title = "报表数据集修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ReportDatasetUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        datasetService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ReportDatasetPermissions.STATUS + "')")
    @Log(title = "报表数据集状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestParam(value = "status", required = false) String status,
                                   @RequestParam(value = "reason", required = false) String reason,
                                   @RequestBody(required = false) ReportDatasetStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        ReportDatasetStatusRequest statusRequest = request == null
                ? new ReportDatasetStatusRequest() : request;
        if (companyId != null && statusRequest.getCompanyId() == null) {
            statusRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(status) && !StringUtils.hasText(statusRequest.getStatus())) {
            statusRequest.setStatus(status);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(statusRequest.getReason())) {
            statusRequest.setReason(reason);
        }
        datasetService.changeStatus(companyId, id, statusRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
