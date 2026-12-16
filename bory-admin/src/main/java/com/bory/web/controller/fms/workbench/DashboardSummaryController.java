package com.bory.web.controller.fms.workbench;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.fms.workbench.service.IDashboardSummaryService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 财务工作台 */
@RestController
@RequestMapping("/fms/workbench")
public class DashboardSummaryController extends BaseController
{
    private final IDashboardSummaryService dashboardService;

    public DashboardSummaryController(IDashboardSummaryService dashboardService)
    {
        this.dashboardService = dashboardService;
    }

    @PreAuthorize("@ss.hasPermi('fms:workbench:view')")
    @GetMapping("/summary")
    public AjaxResult summary(@RequestParam(required = false) Long periodId)
    {
        return success(dashboardService.summary(periodId));
    }
}
