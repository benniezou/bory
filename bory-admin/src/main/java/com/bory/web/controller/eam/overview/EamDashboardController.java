package com.bory.web.controller.eam.overview;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.eam.overview.service.IEamStatisticsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 设备工作台。
 *
 * @author bory
 * @date 2026-12-05
 */
@RestController
@RequestMapping("/eam/dashboard")
public class EamDashboardController extends BaseController
{
    @Autowired
    private IEamStatisticsService statisticsService;

    /** 工作台汇总（状态分布/健康率/MTBF/MTTR/预警/趋势/车间统计/待办） */
    @PreAuthorize("@ss.hasPermi('eam:dashboard:view')")
    @GetMapping("/summary")
    public AjaxResult summary()
    {
        return AjaxResult.success(statisticsService.dashboardSummary());
    }
}
