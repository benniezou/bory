package com.bory.web.controller.gad.report;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.report.snapshot.constants.ReportSnapshotBatchPermissions;
import com.bory.gad.report.snapshot.dto.ReportSnapshotBatchActionRequest;
import com.bory.gad.report.snapshot.dto.ReportSnapshotBatchCreateRequest;
import com.bory.gad.report.snapshot.dto.ReportSnapshotBatchQuery;
import com.bory.gad.report.snapshot.service.IReportSnapshotBatchService;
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

/** 统计快照批次接口（GAD-11 批次9C）：列表、详情、创建、完成、失败（无修改/删除）。 */
@RestController
@RequestMapping("/gad/report/snapshot-batch")
public class ReportSnapshotBatchController extends BaseController {

    private final IReportSnapshotBatchService snapshotBatchService;

    public ReportSnapshotBatchController(IReportSnapshotBatchService snapshotBatchService) {
        this.snapshotBatchService = snapshotBatchService;
    }

    @PreAuthorize("@ss.hasPermi('" + ReportSnapshotBatchPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ReportSnapshotBatchQuery query) {
        return getDataTable(snapshotBatchService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportSnapshotBatchPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(snapshotBatchService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportSnapshotBatchPermissions.ADD + "')")
    @Log(title = "统计快照批次创建", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ReportSnapshotBatchCreateRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(snapshotBatchService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportSnapshotBatchPermissions.COMPLETE + "')")
    @Log(title = "统计快照批次完成", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/complete")
    public AjaxResult complete(@PathVariable("id") Long id,
                               @RequestParam(value = "companyId", required = false) Long companyId,
                               @RequestParam(value = "reason", required = false) String reason,
                               @RequestBody(required = false)
                               ReportSnapshotBatchActionRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        snapshotBatchService.complete(companyId, id, mergeAction(companyId, reason, request),
                idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ReportSnapshotBatchPermissions.FAIL + "')")
    @Log(title = "统计快照批次失败", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/fail")
    public AjaxResult fail(@PathVariable("id") Long id,
                           @RequestParam(value = "companyId", required = false) Long companyId,
                           @RequestParam(value = "reason", required = false) String reason,
                           @RequestBody(required = false)
                           ReportSnapshotBatchActionRequest request,
                           @RequestHeader(value = "Idempotency-Key", required = false)
                           String idempotencyKey) {
        snapshotBatchService.fail(companyId, id, mergeAction(companyId, reason, request),
                idempotencyKey);
        return AjaxResult.success();
    }

    private static ReportSnapshotBatchActionRequest mergeAction(
            Long companyId, String reason, ReportSnapshotBatchActionRequest request) {
        ReportSnapshotBatchActionRequest actionRequest = request == null
                ? new ReportSnapshotBatchActionRequest() : request;
        if (companyId != null && actionRequest.getCompanyId() == null) {
            actionRequest.setCompanyId(companyId);
        }
        if (StringUtils.hasText(reason) && !StringUtils.hasText(actionRequest.getReason())) {
            actionRequest.setReason(reason);
        }
        return actionRequest;
    }
}
