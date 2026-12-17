package com.bory.web.controller.gad.report;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.report.catalog.constants.ReportDefinitionPermissions;
import com.bory.gad.report.catalog.dto.ReportDefinitionNewVersionRequest;
import com.bory.gad.report.catalog.dto.ReportDefinitionPublishRequest;
import com.bory.gad.report.catalog.dto.ReportDefinitionQuery;
import com.bory.gad.report.catalog.dto.ReportDefinitionStatusRequest;
import com.bory.gad.report.catalog.dto.ReportDefinitionUpsertRequest;
import com.bory.gad.report.catalog.service.IReportDefinitionService;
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

/** 报表定义接口（GAD-11 批次9A）：列表、详情、新增、修改、状态流转、发布、版本升级。 */
@RestController
@RequestMapping("/gad/report/definition")
public class ReportDefinitionController extends BaseController {

    private final IReportDefinitionService definitionService;

    public ReportDefinitionController(IReportDefinitionService definitionService) {
        this.definitionService = definitionService;
    }

    @PreAuthorize("@ss.hasPermi('" + ReportDefinitionPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ReportDefinitionQuery query) {
        return getDataTable(definitionService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportDefinitionPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(definitionService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportDefinitionPermissions.ADD + "')")
    @Log(title = "报表定义新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ReportDefinitionUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(definitionService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportDefinitionPermissions.EDIT + "')")
    @Log(title = "报表定义修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ReportDefinitionUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        definitionService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ReportDefinitionPermissions.STATUS + "')")
    @Log(title = "报表定义状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestParam(value = "status", required = false) String status,
                                   @RequestParam(value = "reason", required = false) String reason,
                                   @RequestBody(required = false) ReportDefinitionStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        ReportDefinitionStatusRequest statusRequest = request == null
                ? new ReportDefinitionStatusRequest() : request;
        if (companyId != null && statusRequest.getCompanyId() == null) {
            statusRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(status) && !StringUtils.hasText(statusRequest.getStatus())) {
            statusRequest.setStatus(status);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(statusRequest.getReason())) {
            statusRequest.setReason(reason);
        }
        definitionService.changeStatus(companyId, id, statusRequest, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ReportDefinitionPermissions.PUBLISH + "')")
    @Log(title = "报表定义发布", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/publish")
    public AjaxResult publish(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestParam(value = "reason", required = false) String reason,
                              @RequestBody(required = false) ReportDefinitionPublishRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        ReportDefinitionPublishRequest publishRequest = request == null
                ? new ReportDefinitionPublishRequest() : request;
        if (companyId != null && publishRequest.getCompanyId() == null) {
            publishRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(publishRequest.getReason())) {
            publishRequest.setReason(reason);
        }
        return AjaxResult.success(definitionService.publish(companyId, id, publishRequest,
                idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportDefinitionPermissions.NEW_VERSION + "')")
    @Log(title = "报表定义版本升级", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/{id}/new-version")
    public AjaxResult newVersion(@PathVariable("id") Long id,
                                 @RequestParam(value = "companyId", required = false) Long companyId,
                                 @RequestParam(value = "reason", required = false) String reason,
                                 @RequestBody(required = false)
                                 ReportDefinitionNewVersionRequest request,
                                 @RequestHeader(value = "Idempotency-Key", required = false)
                                 String idempotencyKey) {
        ReportDefinitionNewVersionRequest versionRequest = request == null
                ? new ReportDefinitionNewVersionRequest() : request;
        if (companyId != null && versionRequest.getCompanyId() == null) {
            versionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(versionRequest.getReason())) {
            versionRequest.setReason(reason);
        }
        return AjaxResult.success(definitionService.newVersion(companyId, id, versionRequest,
                idempotencyKey));
    }
}
