package com.bory.web.controller.gad.report;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.report.snapshot.constants.ReportGroupSummaryLinePermissions;
import com.bory.gad.report.snapshot.dto.ReportGroupSummaryLineAppendRequest;
import com.bory.gad.report.snapshot.dto.ReportGroupSummaryLineQuery;
import com.bory.gad.report.snapshot.service.IReportGroupSummaryLineService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 集团汇总明细接口（GAD-11 批次9C）：列表、详情、追加（只追加，无修改/删除）。 */
@RestController
@RequestMapping("/gad/report/group-summary-line")
public class ReportGroupSummaryLineController extends BaseController {

    private final IReportGroupSummaryLineService groupSummaryLineService;

    public ReportGroupSummaryLineController(
            IReportGroupSummaryLineService groupSummaryLineService) {
        this.groupSummaryLineService = groupSummaryLineService;
    }

    @PreAuthorize("@ss.hasPermi('" + ReportGroupSummaryLinePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ReportGroupSummaryLineQuery query) {
        return getDataTable(groupSummaryLineService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportGroupSummaryLinePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(groupSummaryLineService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportGroupSummaryLinePermissions.APPEND + "')")
    @Log(title = "集团汇总明细追加", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult append(@RequestBody ReportGroupSummaryLineAppendRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(groupSummaryLineService.append(request, idempotencyKey));
    }
}
