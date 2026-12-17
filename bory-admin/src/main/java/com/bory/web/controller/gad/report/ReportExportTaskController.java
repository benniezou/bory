package com.bory.web.controller.gad.report;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.report.run.constants.ReportExportTaskPermissions;
import com.bory.gad.report.run.dto.ReportExportTaskActionRequest;
import com.bory.gad.report.run.dto.ReportExportTaskCreateRequest;
import com.bory.gad.report.run.dto.ReportExportTaskQuery;
import com.bory.gad.report.run.service.IReportExportTaskService;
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

/** 报表导出任务接口（GAD-11 批次9B）：列表、详情、创建、开始、完成、失败、取消、过期。 */
@RestController
@RequestMapping("/gad/report/export-task")
public class ReportExportTaskController extends BaseController {

    private final IReportExportTaskService exportTaskService;

    public ReportExportTaskController(IReportExportTaskService exportTaskService) {
        this.exportTaskService = exportTaskService;
    }

    @PreAuthorize("@ss.hasPermi('" + ReportExportTaskPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ReportExportTaskQuery query) {
        return getDataTable(exportTaskService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportExportTaskPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(exportTaskService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportExportTaskPermissions.ADD + "')")
    @Log(title = "报表导出任务创建", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ReportExportTaskCreateRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(exportTaskService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportExportTaskPermissions.START + "')")
    @Log(title = "报表导出任务开始", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/start")
    public AjaxResult start(@PathVariable("id") Long id,
                            @RequestParam(value = "companyId", required = false) Long companyId,
                            @RequestParam(value = "reason", required = false) String reason,
                            @RequestBody(required = false) ReportExportTaskActionRequest request,
                            @RequestHeader(value = "Idempotency-Key", required = false)
                            String idempotencyKey) {
        exportTaskService.start(companyId, id, mergeAction(companyId, reason, request),
                idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ReportExportTaskPermissions.COMPLETE + "')")
    @Log(title = "报表导出任务完成", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/complete")
    public AjaxResult complete(@PathVariable("id") Long id,
                               @RequestParam(value = "companyId", required = false) Long companyId,
                               @RequestParam(value = "reason", required = false) String reason,
                               @RequestBody(required = false) ReportExportTaskActionRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        exportTaskService.complete(companyId, id, mergeAction(companyId, reason, request),
                idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ReportExportTaskPermissions.FAIL + "')")
    @Log(title = "报表导出任务失败", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/fail")
    public AjaxResult fail(@PathVariable("id") Long id,
                           @RequestParam(value = "companyId", required = false) Long companyId,
                           @RequestParam(value = "reason", required = false) String reason,
                           @RequestBody(required = false) ReportExportTaskActionRequest request,
                           @RequestHeader(value = "Idempotency-Key", required = false)
                           String idempotencyKey) {
        exportTaskService.fail(companyId, id, mergeAction(companyId, reason, request),
                idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ReportExportTaskPermissions.CANCEL + "')")
    @Log(title = "报表导出任务取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) ReportExportTaskActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        exportTaskService.cancel(companyId, id, mergeAction(companyId, reason, request),
                idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ReportExportTaskPermissions.EXPIRE + "')")
    @Log(title = "报表导出任务过期", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/expire")
    public AjaxResult expire(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) ReportExportTaskActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        exportTaskService.expire(companyId, id, mergeAction(companyId, reason, request),
                idempotencyKey);
        return AjaxResult.success();
    }

    private static ReportExportTaskActionRequest mergeAction(Long companyId, String reason,
                                                             ReportExportTaskActionRequest request) {
        ReportExportTaskActionRequest actionRequest = request == null
                ? new ReportExportTaskActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        return actionRequest;
    }
}
