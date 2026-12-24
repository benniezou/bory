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
import com.bory.hrm.position.domain.JobGrade;
import com.bory.hrm.position.dto.PositionDtos;
import com.bory.hrm.position.service.IJobGradeService;

@Validated
@RestController
@RequestMapping("/hrm/job-grade")
public class JobGradeController extends BaseController
{
    @Autowired private IJobGradeService jobGradeService;

    @PreAuthorize("@ss.hasPermi('hrm:job-grade:list')")
    @GetMapping("/list")
    public TableDataInfo list(JobGrade query)
    {
        return getDataTable(jobGradeService.selectPage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('hrm:job-grade:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(jobGradeService.getInfo(id));
    }

    @PreAuthorize("@ss.hasPermi('hrm:job-grade:add')")
    @Log(title = "职等管理", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Validated @RequestBody PositionDtos.JobGradeSaveDTO dto)
    {
        return success(jobGradeService.create(dto.toEntity(), getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:job-grade:edit')")
    @Log(title = "职等管理", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Validated @RequestBody PositionDtos.JobGradeSaveDTO dto)
    {
        return success(jobGradeService.update(dto.toEntity(), getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:job-grade:remove')")
    @Log(title = "职等管理", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        jobGradeService.remove(id, getUserId());
        return success();
    }
}
