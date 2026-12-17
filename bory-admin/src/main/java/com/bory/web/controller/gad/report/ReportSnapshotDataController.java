package com.bory.web.controller.gad.report;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.report.snapshot.constants.ReportSnapshotDataPermissions;
import com.bory.gad.report.snapshot.dto.ReportSnapshotDataAppendRequest;
import com.bory.gad.report.snapshot.dto.ReportSnapshotDataQuery;
import com.bory.gad.report.snapshot.service.IReportSnapshotDataService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 统计快照明细接口（GAD-11 批次9C）：列表、详情、追加（只追加，无修改/删除）。 */
@RestController
@RequestMapping("/gad/report/snapshot-data")
public class ReportSnapshotDataController extends BaseController {

    private final IReportSnapshotDataService snapshotDataService;

    public ReportSnapshotDataController(IReportSnapshotDataService snapshotDataService) {
        this.snapshotDataService = snapshotDataService;
    }

    @PreAuthorize("@ss.hasPermi('" + ReportSnapshotDataPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ReportSnapshotDataQuery query) {
        return getDataTable(snapshotDataService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportSnapshotDataPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(snapshotDataService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportSnapshotDataPermissions.APPEND + "')")
    @Log(title = "统计快照明细追加", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult append(@RequestBody ReportSnapshotDataAppendRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(snapshotDataService.append(request, idempotencyKey));
    }
}
