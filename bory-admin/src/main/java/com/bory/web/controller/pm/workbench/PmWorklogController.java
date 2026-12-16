package com.bory.web.controller.pm.workbench;

import jakarta.validation.Valid;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.pm.domain.PmProjectWorklog;
import com.bory.pm.service.IPmProjectWorklogService;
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

/**
 * 项目工时Controller
 *
 * @author bory
 * @date 2026-12-08
 */
@RestController
@RequestMapping("/pm/worklog")
public class PmWorklogController extends BaseController
{
    private final IPmProjectWorklogService worklogService;

    public PmWorklogController(IPmProjectWorklogService worklogService)
    {
        this.worklogService = worklogService;
    }

    @PreAuthorize("@ss.hasPermi('pm:task:worklog')")
    @GetMapping("/list")
    public TableDataInfo list(PmProjectWorklog query,
                              @RequestParam(required = false) String beginDate,
                              @RequestParam(required = false) String endDate)
    {
        return getDataTable(worklogService.pageWorklogs(startPage(), query, beginDate, endDate));
    }

    @PreAuthorize("@ss.hasPermi('pm:task:worklog')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(worklogService.getWorklogById(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:task:worklog')")
    @Log(title = "项目工时", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody PmProjectWorklog worklog)
    {
        Long id = worklogService.createWorklog(worklog);
        return AjaxResult.success("新增成功", String.valueOf(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:task:worklog')")
    @Log(title = "项目工时", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody PmProjectWorklog worklog)
    {
        return toAjax(worklogService.updateWorklog(worklog));
    }

    @PreAuthorize("@ss.hasPermi('pm:task:worklog')")
    @Log(title = "项目工时", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable Long id)
    {
        return toAjax(worklogService.confirmWorklog(id));
    }

    @PreAuthorize("@ss.hasPermi('pm:task:worklog')")
    @Log(title = "项目工时", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/void")
    public AjaxResult voidWorklog(@PathVariable Long id, @RequestParam(required = false) String reason)
    {
        return toAjax(worklogService.voidWorklog(id, reason));
    }

    @PreAuthorize("@ss.hasPermi('pm:task:worklog')")
    @Log(title = "项目工时", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(worklogService.deleteWorklogs(ids));
    }
}
