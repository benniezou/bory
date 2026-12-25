package com.bory.web.controller.fms.gl;

import com.bory.common.annotation.RateLimiter;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.LimitType;
import com.bory.fms.gl.service.IGlReportService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 总账报表：试算平衡 / 总账 / 按科目明细账 / 资产负债表 / 利润表 / 现金流量表（只读） */
@RestController
@RequestMapping("/fms/gl/report")
public class GlReportController extends BaseController
{
    private final IGlReportService reportService;

    public GlReportController(IGlReportService reportService)
    {
        this.reportService = reportService;
    }

    @PreAuthorize("@ss.hasPermi('fms:report:list')")
    @RateLimiter(time = 60, count = 30, limitType = LimitType.IP)
    @GetMapping("/trial-balance")
    public AjaxResult trialBalance(@RequestParam Long periodId,
            @RequestParam(required = false) Long subjectId,
            @RequestParam(required = false) String currencyCode,
            @RequestParam(defaultValue = "true") boolean onlyNonZero)
    {
        return success(reportService.trialBalance(periodId, subjectId, currencyCode, onlyNonZero));
    }

    @PreAuthorize("@ss.hasPermi('fms:report:list')")
    @RateLimiter(time = 60, count = 30, limitType = LimitType.IP)
    @GetMapping("/general-ledger")
    public AjaxResult generalLedger(@RequestParam Integer fiscalYear,
            @RequestParam(required = false) Long subjectId,
            @RequestParam(required = false) String currencyCode)
    {
        return success(reportService.generalLedger(fiscalYear, subjectId, currencyCode));
    }

    @PreAuthorize("@ss.hasPermi('fms:report:list')")
    @RateLimiter(time = 60, count = 30, limitType = LimitType.IP)
    @GetMapping("/detail-ledger")
    public AjaxResult detailLedger(@RequestParam Long periodId,
            @RequestParam Long subjectId,
            @RequestParam(required = false) String currencyCode)
    {
        return success(reportService.subsidiaryLedger(periodId, subjectId, currencyCode));
    }

    @PreAuthorize("@ss.hasPermi('fms:report:list')")
    @RateLimiter(time = 60, count = 30, limitType = LimitType.IP)
    @GetMapping("/balance-sheet")
    public AjaxResult balanceSheet(@RequestParam Long periodId)
    {
        return success(reportService.balanceSheet(periodId));
    }

    @PreAuthorize("@ss.hasPermi('fms:report:list')")
    @RateLimiter(time = 60, count = 30, limitType = LimitType.IP)
    @GetMapping("/income-statement")
    public AjaxResult incomeStatement(@RequestParam Long periodId)
    {
        return success(reportService.incomeStatement(periodId));
    }

    @PreAuthorize("@ss.hasPermi('fms:report:list')")
    @RateLimiter(time = 60, count = 30, limitType = LimitType.IP)
    @GetMapping("/cash-flow")
    public AjaxResult cashFlow(@RequestParam Long periodId)
    {
        return success(reportService.cashFlow(periodId));
    }
}
