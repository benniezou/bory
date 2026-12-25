package com.bory.web.controller.pm.project;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RateLimiter;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.enums.LimitType;
import com.bory.common.utils.poi.ExcelUtil;
import com.bory.pm.domain.ProjectTask;
import com.bory.pm.domain.dto.TaskActionDTO;
import com.bory.pm.domain.dto.TaskDependencyDTO;
import com.bory.pm.domain.dto.TaskSaveDTO;
import com.bory.pm.domain.vo.TaskExportVO;
import com.bory.pm.service.IProjectTaskService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 项目任务Controller
 *
 * @author bory
 * @date 2026-12-08
 */
@RestController
@RequestMapping("/pm/task")
public class ProjectTaskController extends BaseController
{
    private final IProjectTaskService taskService;

    public ProjectTaskController(IProjectTaskService taskService)
    {
        this.taskService = taskService;
    }

    @PreAuthorize("@ss.hasPermi('pm:task:list')")
    @GetMapping("/list")
    public TableDataInfo list(ProjectTask query)
    {
        return getDataTable(taskService.pageTasks(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('pm:task:query')")
    @GetMapping("/project/{projectId}")
    public AjaxResult listByProject(@PathVariable Long projectId)
    {
        return success(taskService.listProjectTasks(projectId));
    }

    @PreAuthorize("@ss.hasPermi('pm:task:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(taskService.getTaskDetail(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:task:add')")
    @Log(title = "项目任务", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody TaskSaveDTO dto)
    {
        Long id = taskService.createTask(dto);
        return AjaxResult.success("新增成功", String.valueOf(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:task:edit')")
    @Log(title = "项目任务", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody TaskSaveDTO dto)
    {
        return toAjax(taskService.updateTask(dto));
    }

    @PreAuthorize("@ss.hasPermi('pm:task:remove')")
    @Log(title = "项目任务", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(taskService.deleteTasks(ids));
    }

    @PreAuthorize("@ss.hasPermi('pm:task:progress')")
    @Log(title = "任务进度", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/action")
    public AjaxResult action(@PathVariable Long id, @Valid @RequestBody TaskActionDTO dto)
    {
        return toAjax(taskService.action(id, dto));
    }

    @PreAuthorize("@ss.hasPermi('pm:task:query')")
    @GetMapping("/dependency/list")
    public AjaxResult dependencyList(@RequestParam Long projectId)
    {
        return success(taskService.listDependencies(projectId));
    }

    @PreAuthorize("@ss.hasPermi('pm:task:dependency')")
    @Log(title = "任务依赖", businessType = BusinessType.INSERT)
    @PostMapping("/dependency")
    public AjaxResult addDependency(@Valid @RequestBody TaskDependencyDTO dto)
    {
        Long id = taskService.addDependency(dto);
        return AjaxResult.success("新增成功", String.valueOf(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:task:dependency')")
    @Log(title = "任务依赖", businessType = BusinessType.DELETE)
    @DeleteMapping("/dependency/{id}")
    public AjaxResult removeDependency(@PathVariable Long id)
    {
        return toAjax(taskService.removeDependency(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:task:member')")
    @Log(title = "任务成员", businessType = BusinessType.UPDATE)
    @PutMapping("/{taskId}/member/{memberId}/status")
    public AjaxResult updateMemberStatus(@PathVariable Long taskId, @PathVariable Long memberId,
                                         @RequestParam String memberStatus,
                                         @RequestParam(required = false) String remark)
    {
        return toAjax(taskService.updateMemberStatus(taskId, memberId, memberStatus, remark));
    }

    @PreAuthorize("@ss.hasPermi('pm:task:export')")
    @Log(title = "项目任务", businessType = BusinessType.EXPORT)
    @RateLimiter(time = 60, count = 10, limitType = LimitType.IP)
    @PostMapping("/export")
    public void export(HttpServletResponse response, ProjectTask query)
    {
        List<ProjectTask> records = taskService.pageTasks(startExport(), query).getRecords();
        checkExportRows(records, "任务数据");
        List<TaskExportVO> rows = records.stream().map(TaskExportVO::from).toList();
        ExcelUtil<TaskExportVO> util = new ExcelUtil<>(TaskExportVO.class);
        util.exportExcel(response, rows, "任务数据");
    }
}
