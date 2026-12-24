package com.bory.web.controller.gad.affair;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.gad.affair.seal.constants.SealPermissions;
import com.bory.gad.affair.seal.dto.SealReportQuery;
import com.bory.gad.affair.seal.service.ISealReportService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 印章统计报表接口（SEAL-01..07，GAD 单公司口径，金额按币种隔离统计）。 */
@RestController
@RequestMapping("/gad/affair/seal-report")
public class AffairSealReportController extends BaseController {

    private final ISealReportService sealReportService;

    public AffairSealReportController(ISealReportService sealReportService) {
        this.sealReportService = sealReportService;
    }

    @PreAuthorize("@ss.hasPermi('" + SealPermissions.REPORT + "')")
    @GetMapping("/archive")
    public AjaxResult archive(SealReportQuery query) {
        return AjaxResult.success(sealReportService.archiveReport(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SealPermissions.REPORT + "')")
    @GetMapping("/usage")
    public AjaxResult usage(SealReportQuery query) {
        return AjaxResult.success(sealReportService.usageReport(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SealPermissions.REPORT + "')")
    @GetMapping("/application")
    public AjaxResult application(SealReportQuery query) {
        return AjaxResult.success(sealReportService.applicationReport(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SealPermissions.REPORT + "')")
    @GetMapping("/contract")
    public AjaxResult contract(SealReportQuery query) {
        return AjaxResult.success(sealReportService.contractReport(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SealPermissions.REPORT + "')")
    @GetMapping("/expiry-warning")
    public AjaxResult expiryWarning(SealReportQuery query) {
        return AjaxResult.success(sealReportService.expiryWarningReport(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SealPermissions.REPORT + "')")
    @GetMapping("/counterparty")
    public AjaxResult counterparty(SealReportQuery query) {
        return AjaxResult.success(sealReportService.counterpartyReport(query));
    }

    @PreAuthorize("@ss.hasPermi('" + SealPermissions.REPORT + "')")
    @GetMapping("/usage-detail")
    public AjaxResult usageDetail(SealReportQuery query) {
        return AjaxResult.success(sealReportService.usageDetailReport(query));
    }
}
