package com.bory.web.controller.hrm.position;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.hrm.position.domain.Job;
import com.bory.hrm.position.dto.PositionDtos;
import com.bory.hrm.position.service.IJobService;

@Validated
@RestController("hrmPositionJobController")
@RequestMapping("/hrm/job")
public class JobController extends BaseController
{
    @Autowired private IJobService jobService;

    @PreAuthorize("@ss.hasPermi('hrm:job:list')")
    @GetMapping("/list")
    public TableDataInfo list(Job query)
    {
        return getDataTable(jobService.selectPage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('hrm:job:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(jobService.getInfo(id));
    }

    @PreAuthorize("@ss.hasPermi('hrm:job:add')")
    @Log(title = "职务管理", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Validated @RequestBody PositionDtos.JobSaveDTO dto)
    {
        return success(jobService.create(dto.toEntity(), getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:job:edit')")
    @Log(title = "职务管理", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Validated @RequestBody PositionDtos.JobSaveDTO dto)
    {
        return success(jobService.update(dto.toEntity(), getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:job:remove')")
    @Log(title = "职务管理", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        jobService.remove(id, getUserId());
        return success();
    }
}
