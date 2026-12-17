package com.bory.web.controller.gad.report;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.report.catalog.constants.ReportCategoryPermissions;
import com.bory.gad.report.catalog.dto.ReportCategoryQuery;
import com.bory.gad.report.catalog.dto.ReportCategoryStatusRequest;
import com.bory.gad.report.catalog.dto.ReportCategoryUpsertRequest;
import com.bory.gad.report.catalog.service.IReportCategoryService;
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

/** 报表分类接口（GAD-11 批次9A）：列表、详情、新增、修改、状态流转。 */
@RestController
@RequestMapping("/gad/report/category")
public class ReportCategoryController extends BaseController {

    private final IReportCategoryService categoryService;

    public ReportCategoryController(IReportCategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @PreAuthorize("@ss.hasPermi('" + ReportCategoryPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ReportCategoryQuery query) {
        return getDataTable(categoryService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportCategoryPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(categoryService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportCategoryPermissions.ADD + "')")
    @Log(title = "报表分类新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ReportCategoryUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(categoryService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportCategoryPermissions.EDIT + "')")
    @Log(title = "报表分类修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ReportCategoryUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        categoryService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ReportCategoryPermissions.STATUS + "')")
    @Log(title = "报表分类状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestParam(value = "status", required = false) String status,
                                   @RequestParam(value = "reason", required = false) String reason,
                                   @RequestBody(required = false) ReportCategoryStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        ReportCategoryStatusRequest statusRequest = request == null
                ? new ReportCategoryStatusRequest() : request;
        if (companyId != null && statusRequest.getCompanyId() == null) {
            statusRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(status) && !StringUtils.hasText(statusRequest.getStatus())) {
            statusRequest.setStatus(status);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(statusRequest.getReason())) {
            statusRequest.setReason(reason);
        }
        categoryService.changeStatus(companyId, id, statusRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
