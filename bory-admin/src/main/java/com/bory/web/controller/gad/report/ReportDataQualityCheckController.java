package com.bory.web.controller.gad.report;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.report.governance.constants.ReportDataQualityCheckPermissions;
import com.bory.gad.report.governance.dto.ReportDataQualityCheckQuery;
import com.bory.gad.report.governance.dto.ReportDataQualityCheckRecordRequest;
import com.bory.gad.report.governance.service.IReportDataQualityCheckService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 报表数据质量检查接口（GAD-11 批次9C）：列表、详情、登记（只登记，无修改/删除）。 */
@RestController
@RequestMapping("/gad/report/data-quality-check")
public class ReportDataQualityCheckController extends BaseController {

    private final IReportDataQualityCheckService dataQualityCheckService;

    public ReportDataQualityCheckController(
            IReportDataQualityCheckService dataQualityCheckService) {
        this.dataQualityCheckService = dataQualityCheckService;
    }

    @PreAuthorize("@ss.hasPermi('" + ReportDataQualityCheckPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ReportDataQualityCheckQuery query) {
        return getDataTable(dataQualityCheckService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportDataQualityCheckPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(dataQualityCheckService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportDataQualityCheckPermissions.RECORD + "')")
    @Log(title = "数据质量检查登记", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult record(@RequestBody ReportDataQualityCheckRecordRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(dataQualityCheckService.record(request, idempotencyKey));
    }
}
