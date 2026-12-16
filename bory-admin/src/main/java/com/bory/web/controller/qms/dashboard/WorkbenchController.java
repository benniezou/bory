package com.bory.web.controller.qms.dashboard;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.qms.dashboard.service.IDashboardService;

/**
 * 质量工作台Controller
 *
 * @author bory
 * @date 2026-12-09
 */
@RestController
@RequestMapping("/qms/workbench")
public class WorkbenchController extends BaseController
{
    @Autowired
    private IDashboardService dashboardService;

    /**
     * 工作台概览统计
     */
    @PreAuthorize("@ss.hasPermi('qms:workbench:view')")
    @GetMapping("/overview")
    public AjaxResult overview()
    {
        return success(dashboardService.overview());
    }
}
