package com.bory.web.controller.pm.workbench;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.pm.service.IProjectWorkbenchService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 项目工作台Controller
 *
 * @author bory
 * @date 2026-12-08
 */
@RestController
@RequestMapping("/pm/workbench")
public class ProjectWorkbenchController extends BaseController
{
    private final IProjectWorkbenchService workbenchService;

    public ProjectWorkbenchController(IProjectWorkbenchService workbenchService)
    {
        this.workbenchService = workbenchService;
    }

    /**
     * 工作台统计（只读聚合）
     */
    @PreAuthorize("@ss.hasPermi('pm:workbench:view')")
    @GetMapping("/stats")
    public AjaxResult stats()
    {
        return AjaxResult.success(workbenchService.stats());
    }
}
