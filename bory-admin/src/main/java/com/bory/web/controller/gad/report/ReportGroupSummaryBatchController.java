package com.bory.web.controller.gad.report;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.report.snapshot.constants.ReportGroupSummaryBatchPermissions;
import com.bory.gad.report.snapshot.dto.ReportGroupSummaryBatchActionRequest;
import com.bory.gad.report.snapshot.dto.ReportGroupSummaryBatchCreateRequest;
import com.bory.gad.report.snapshot.dto.ReportGroupSummaryBatchQuery;
import com.bory.gad.report.snapshot.service.IReportGroupSummaryBatchService;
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

/** 集团报表汇总批次接口（GAD-11 批次9C）：集团级列表、详情、创建、完成、失败（无修改/删除）。 */
@RestController
@RequestMapping("/gad/report/group-summary-batch")
public class ReportGroupSummaryBatchController extends BaseController {

    private final IReportGroupSummaryBatchService groupSummaryBatchService;

    public ReportGroupSummaryBatchController(
            IReportGroupSummaryBatchService groupSummaryBatchService) {
        this.groupSummaryBatchService = groupSummaryBatchService;
    }

    @PreAuthorize("@ss.hasPermi('" + ReportGroupSummaryBatchPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ReportGroupSummaryBatchQuery query) {
        return getDataTable(groupSummaryBatchService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportGroupSummaryBatchPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id) {
        return AjaxResult.success(groupSummaryBatchService.detail(id));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportGroupSummaryBatchPermissions.ADD + "')")
    @Log(title = "集团汇总批次创建", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ReportGroupSummaryBatchCreateRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(groupSummaryBatchService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportGroupSummaryBatchPermissions.COMPLETE + "')")
    @Log(title = "集团汇总批次完成", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/complete")
    public AjaxResult complete(@PathVariable("id") Long id,
                               @RequestParam(value = "reason", required = false) String reason,
                               @RequestBody(required = false)
                               ReportGroupSummaryBatchActionRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        groupSummaryBatchService.complete(id, mergeAction(reason, request), idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ReportGroupSummaryBatchPermissions.FAIL + "')")
    @Log(title = "集团汇总批次失败", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/fail")
    public AjaxResult fail(@PathVariable("id") Long id,
                           @RequestParam(value = "reason", required = false) String reason,
                           @RequestBody(required = false)
                           ReportGroupSummaryBatchActionRequest request,
                           @RequestHeader(value = "Idempotency-Key", required = false)
                           String idempotencyKey) {
        groupSummaryBatchService.fail(id, mergeAction(reason, request), idempotencyKey);
        return AjaxResult.success();
    }

    private static ReportGroupSummaryBatchActionRequest mergeAction(
            String reason, ReportGroupSummaryBatchActionRequest request) {
        ReportGroupSummaryBatchActionRequest actionRequest = request == null
                ? new ReportGroupSummaryBatchActionRequest() : request;
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        return actionRequest;
    }
}
