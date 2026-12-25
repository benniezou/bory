package com.bory.web.controller.gad.supply;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RateLimiter;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.common.enums.LimitType;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.dto.ReportQuery;
import com.bory.gad.purchase.service.ReportService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 采购统计报表接口（GAD-02.1.9）。
 *
 * <p>只读聚合：报表编号限 PR-01～PR-10 目录内，目录外拒绝；
 * 金额一律字符串输出、按币种分组，不提供跨币种合计；
 * 下钻端点重新走权限校验，不继承上游过滤（裁决 8）；
 * 导出必落 gad_report_export_log（含数据范围快照）。
 */
@RestController
@RequestMapping("/gad/supply/report")
public class SupplyReportController extends BaseController {

    private final ReportService reportService;

    public SupplyReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    /** 报表目录（编号 + 名称），前端报表下拉。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.REPORT_LIST + "')")
    @RateLimiter(time = 60, count = 30, limitType = LimitType.IP)
    @GetMapping("/catalog")
    public AjaxResult catalog() {
        return AjaxResult.success(reportService.catalog());
    }

    /** 取数：返回列定义 + 行数据 + 数据状态标注（REALTIME / SNAPSHOT / PROVISIONAL）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.REPORT_QUERY + "')")
    @RateLimiter(time = 60, count = 30, limitType = LimitType.IP)
    @PostMapping("/query")
    public AjaxResult query(@RequestBody ReportQuery query) {
        return AjaxResult.success(reportService.query(query));
    }

    // ------------------------------------------------------------ 下钻（二次鉴权）

    /** 供应商排行 → 交易明细下钻：权限校验重跑。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.REPORT_QUERY + "')")
    @RateLimiter(time = 60, count = 30, limitType = LimitType.IP)
    @PostMapping("/drill/supplier")
    public AjaxResult drillSupplier(@RequestBody ReportQuery query) {
        return AjaxResult.success(reportService.drillSupplierDetail(query));
    }

    /** 台账行 → 执行单下钻（PR-08）：视图行存在性重新校验。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.REPORT_QUERY + "')")
    @RateLimiter(time = 60, count = 30, limitType = LimitType.IP)
    @PostMapping("/drill/execution")
    public AjaxResult drillExecution(@RequestBody ReportQuery query) {
        return AjaxResult.success(reportService.drillExecution(query));
    }

    // ------------------------------------------------------------ 导出留痕

    /**
     * 导出取数：同 query 口径，服务端同步写导出留痕后回传行集
     * （前端用 download.excel；超 5 万行拒绝并提示收窄期间）。
     */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.REPORT_EXPORT + "')")
    @Log(title = "采购报表导出", businessType = BusinessType.EXPORT)
    @RepeatSubmit
    @RateLimiter(time = 60, count = 10, limitType = LimitType.IP)
    @PostMapping("/export")
    public AjaxResult export(@RequestBody ReportQuery query,
                             @RequestParam(value = "fileName", required = false) String fileName) {
        return AjaxResult.success(reportService.exportRows(query, fileName));
    }

    /** 导出留痕查询（近 N 条，含过滤器快照与数据范围）。 */
    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.REPORT_QUERY + "')")
    @RateLimiter(time = 60, count = 30, limitType = LimitType.IP)
    @GetMapping("/export-logs")
    public AjaxResult exportLogs(
                                 @RequestParam(value = "reportCode", required = false) String reportCode,
                                 @RequestParam(value = "limit", required = false) Integer limit) {
        return AjaxResult.success(reportService.exportLogs( reportCode, limit));
    }
}
