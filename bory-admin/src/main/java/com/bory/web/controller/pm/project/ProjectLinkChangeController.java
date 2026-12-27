package com.bory.web.controller.pm.project;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.pm.service.IProjectLinkChangeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 项目关联变更留痕查询Controller（准入矩阵行⑤：五态历史全部只读可查）。
 *
 * @author bory
 * @date 2026-12-28
 */
@RestController
@RequestMapping("/pm/project")
public class ProjectLinkChangeController extends BaseController
{
    @Autowired
    private IProjectLinkChangeService projectLinkChangeService;

    /**
     * 按项目查关联变更时间线（新旧归属命中即返回，变更时间倒序）
     */
    @PreAuthorize("@ss.hasPermi('pm:project:link:query')")
    @GetMapping("/{projectId}/link-changes")
    public AjaxResult listLinkChanges(@PathVariable Long projectId)
    {
        return success(projectLinkChangeService.listByProject(projectId));
    }
}
