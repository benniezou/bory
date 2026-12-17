package com.bory.web.controller.gad.report;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.report.run.constants.ReportRunPermissions;
import com.bory.gad.report.run.dto.ReportRunActionRequest;
import com.bory.gad.report.run.dto.ReportRunCreateRequest;
import com.bory.gad.report.run.dto.ReportRunQuery;
import com.bory.gad.report.run.service.IReportRunService;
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

/** 报表运行记录接口（GAD-11 批次9B）：列表、详情、创建、开始、完成、失败、取消。 */
@RestController
@RequestMapping("/gad/report/run")
public class ReportRunController extends BaseController {

    private final IReportRunService runService;

    public ReportRunController(IReportRunService runService) {
        this.runService = runService;
    }

    @PreAuthorize("@ss.hasPermi('" + ReportRunPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ReportRunQuery query) {
        return getDataTable(runService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportRunPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(runService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportRunPermissions.ADD + "')")
    @Log(title = "报表运行创建", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ReportRunCreateRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(runService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportRunPermissions.START + "')")
    @Log(title = "报表运行开始", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/start")
    public AjaxResult start(@PathVariable("id") Long id,
                            @RequestParam(value = "companyId", required = false) Long companyId,
                            @RequestParam(value = "reason", required = false) String reason,
                            @RequestBody(required = false) ReportRunActionRequest request,
                            @RequestHeader(value = "Idempotency-Key", required = false)
                            String idempotencyKey) {
        runService.start(companyId, id, mergeAction(companyId, reason, request), idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ReportRunPermissions.COMPLETE + "')")
    @Log(title = "报表运行完成", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/complete")
    public AjaxResult complete(@PathVariable("id") Long id,
                               @RequestParam(value = "companyId", required = false) Long companyId,
                               @RequestParam(value = "reason", required = false) String reason,
                               @RequestBody(required = false) ReportRunActionRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        runService.complete(companyId, id, mergeAction(companyId, reason, request), idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ReportRunPermissions.FAIL + "')")
    @Log(title = "报表运行失败", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/fail")
    public AjaxResult fail(@PathVariable("id") Long id,
                           @RequestParam(value = "companyId", required = false) Long companyId,
                           @RequestParam(value = "reason", required = false) String reason,
                           @RequestBody(required = false) ReportRunActionRequest request,
                           @RequestHeader(value = "Idempotency-Key", required = false)
                           String idempotencyKey) {
        runService.fail(companyId, id, mergeAction(companyId, reason, request), idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ReportRunPermissions.CANCEL + "')")
    @Log(title = "报表运行取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestBody(required = false) ReportRunActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        runService.cancel(companyId, id, mergeAction(companyId, reason, request), idempotencyKey);
        return AjaxResult.success();
    }

    private static ReportRunActionRequest mergeAction(Long companyId, String reason,
                                                      ReportRunActionRequest request) {
        ReportRunActionRequest actionRequest = request == null ? new ReportRunActionRequest()
                : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        return actionRequest;
    }
}
