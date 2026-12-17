package com.bory.web.controller.gad.report;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.report.catalog.constants.ReportDatasetFieldPermissions;
import com.bory.gad.report.catalog.dto.ReportDatasetFieldQuery;
import com.bory.gad.report.catalog.dto.ReportDatasetFieldStatusRequest;
import com.bory.gad.report.catalog.dto.ReportDatasetFieldUpsertRequest;
import com.bory.gad.report.catalog.service.IReportDatasetFieldService;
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

/** 数据集字段接口（GAD-11 批次9A）：字段白名单列表、详情、新增、修改、启停。 */
@RestController
@RequestMapping("/gad/report/dataset-field")
public class ReportDatasetFieldController extends BaseController {

    private final IReportDatasetFieldService fieldService;

    public ReportDatasetFieldController(IReportDatasetFieldService fieldService) {
        this.fieldService = fieldService;
    }

    @PreAuthorize("@ss.hasPermi('" + ReportDatasetFieldPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ReportDatasetFieldQuery query) {
        return getDataTable(fieldService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportDatasetFieldPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(fieldService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportDatasetFieldPermissions.ADD + "')")
    @Log(title = "数据集字段新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ReportDatasetFieldUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(fieldService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportDatasetFieldPermissions.EDIT + "')")
    @Log(title = "数据集字段修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ReportDatasetFieldUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        fieldService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ReportDatasetFieldPermissions.STATUS + "')")
    @Log(title = "数据集字段状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestParam(value = "status", required = false) String status,
                                   @RequestParam(value = "reason", required = false) String reason,
                                   @RequestBody(required = false)
                                   ReportDatasetFieldStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        ReportDatasetFieldStatusRequest statusRequest = request == null
                ? new ReportDatasetFieldStatusRequest() : request;
        if (companyId != null && statusRequest.getCompanyId() == null) {
            statusRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(status) && !StringUtils.hasText(statusRequest.getStatus())) {
            statusRequest.setStatus(status);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(statusRequest.getReason())) {
            statusRequest.setReason(reason);
        }
        fieldService.changeStatus(companyId, id, statusRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
