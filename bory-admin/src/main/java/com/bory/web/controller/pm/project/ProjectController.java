package com.bory.web.controller.pm.project;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RateLimiter;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.enums.LimitType;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.poi.ExcelUtil;
import com.bory.pm.domain.Project;
import com.bory.pm.domain.dto.ProjectStatusDTO;
import com.bory.pm.domain.vo.ProjectExportVO;
import com.bory.pm.service.IProjectService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 项目主档Controller
 *
 * @author bory
 * @date 2026-12-08
 */
@RestController
@RequestMapping("/pm/project")
public class ProjectController extends BaseController
{
    private final IProjectService projectService;

    public ProjectController(IProjectService projectService)
    {
        this.projectService = projectService;
    }

    @PreAuthorize("@ss.hasPermi('pm:project:list')")
    @GetMapping("/list")
    public TableDataInfo list(Project query)
    {
        return getDataTable(projectService.pageProjects(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:list')")
    @GetMapping("/my")
    public TableDataInfo my(Project query)
    {
        return getDataTable(projectService.pageMyProjects(startPage(), query, SecurityUtils.getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        projectService.requireProjectReadAccess(id);
        return success(projectService.getProjectById(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:query')")
    @GetMapping("/{id}/overview")
    public AjaxResult overview(@PathVariable Long id)
    {
        projectService.requireProjectReadAccess(id);
        return success(projectService.getOverview(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:query')")
    @GetMapping("/{id}/status-log")
    public AjaxResult statusLog(@PathVariable Long id)
    {
        projectService.requireProjectReadAccess(id);
        return success(projectService.listStatusLog(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:add')")
    @Log(title = "项目管理", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody Project project)
    {
        Long id = projectService.createProject(project);
        return AjaxResult.success("新增成功", String.valueOf(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:edit')")
    @Log(title = "项目管理", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody Project project)
    {
        return toAjax(projectService.updateProject(project));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:remove')")
    @Log(title = "项目管理", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(projectService.deleteProjects(ids));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:status')")
    @Log(title = "项目状态", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable Long id, @Valid @RequestBody ProjectStatusDTO dto)
    {
        return toAjax(projectService.changeStatus(id, dto));
    }

    @PreAuthorize("@ss.hasPermi('pm:project:export')")
    @Log(title = "项目管理", businessType = BusinessType.EXPORT)
    @RateLimiter(time = 60, count = 10, limitType = LimitType.IP)
    @PostMapping("/export")
    public void export(HttpServletResponse response, Project query)
    {
        List<Project> records = projectService.pageProjects(startExport(), query).getRecords();
        checkExportRows(records, "项目数据");
        List<ProjectExportVO> rows = records.stream().map(ProjectExportVO::from).toList();
        ExcelUtil<ProjectExportVO> util = new ExcelUtil<>(ProjectExportVO.class);
        util.exportExcel(response, rows, "项目数据");
    }
}
