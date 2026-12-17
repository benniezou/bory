package com.bory.web.controller.gad.report;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.report.run.constants.ReportSchedulePermissions;
import com.bory.gad.report.run.dto.ReportScheduleQuery;
import com.bory.gad.report.run.dto.ReportScheduleStatusRequest;
import com.bory.gad.report.run.dto.ReportScheduleUpsertRequest;
import com.bory.gad.report.run.service.IReportScheduleService;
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

/** 报表定时运行计划接口（GAD-11 批次9B）：列表、详情、新增、修改、状态变更。 */
@RestController
@RequestMapping("/gad/report/schedule")
public class ReportScheduleController extends BaseController {

    private final IReportScheduleService scheduleService;

    public ReportScheduleController(IReportScheduleService scheduleService) {
        this.scheduleService = scheduleService;
    }

    @PreAuthorize("@ss.hasPermi('" + ReportSchedulePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ReportScheduleQuery query) {
        return getDataTable(scheduleService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportSchedulePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(scheduleService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportSchedulePermissions.ADD + "')")
    @Log(title = "报表定时计划新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ReportScheduleUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(scheduleService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportSchedulePermissions.EDIT + "')")
    @Log(title = "报表定时计划修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ReportScheduleUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        scheduleService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ReportSchedulePermissions.STATUS + "')")
    @Log(title = "报表定时计划状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestParam(value = "status", required = false) String status,
                                   @RequestParam(value = "reason", required = false) String reason,
                                   @RequestBody(required = false) ReportScheduleStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        ReportScheduleStatusRequest statusRequest = request == null
                ? new ReportScheduleStatusRequest() : request;
        if (companyId != null && statusRequest.getCompanyId() == null) {
            statusRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(status) && !StringUtils.hasText(statusRequest.getStatus())) {
            statusRequest.setStatus(status);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(statusRequest.getReason())) {
            statusRequest.setReason(reason);
        }
        scheduleService.changeStatus(companyId, id, statusRequest, idempotencyKey);
        return AjaxResult.success();
    }
}
