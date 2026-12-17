package com.bory.web.controller.gad.report;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.report.governance.constants.ReportAccessAuditPermissions;
import com.bory.gad.report.governance.dto.ReportAccessAuditQuery;
import com.bory.gad.report.governance.dto.ReportAccessAuditRecordRequest;
import com.bory.gad.report.governance.service.IReportAccessAuditService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 报表访问审计接口（GAD-11 批次9C）：列表、详情、登记（只追加，无修改/删除）。 */
@RestController
@RequestMapping("/gad/report/access-audit")
public class ReportAccessAuditController extends BaseController {

    private final IReportAccessAuditService accessAuditService;

    public ReportAccessAuditController(IReportAccessAuditService accessAuditService) {
        this.accessAuditService = accessAuditService;
    }

    @PreAuthorize("@ss.hasPermi('" + ReportAccessAuditPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ReportAccessAuditQuery query) {
        return getDataTable(accessAuditService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportAccessAuditPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(accessAuditService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ReportAccessAuditPermissions.RECORD + "')")
    @Log(title = "报表访问审计登记", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult record(@RequestBody ReportAccessAuditRecordRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(accessAuditService.record(request, idempotencyKey));
    }
}
