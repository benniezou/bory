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
import com.bory.hrm.position.domain.JobCategory;
import com.bory.hrm.position.dto.PositionDtos;
import com.bory.hrm.position.service.IJobCategoryService;

@Validated
@RestController
@RequestMapping("/hrm/job-category")
public class JobCategoryController extends BaseController
{
    @Autowired private IJobCategoryService jobCategoryService;

    @PreAuthorize("@ss.hasPermi('hrm:job-category:list')")
    @GetMapping("/list")
    public TableDataInfo list(JobCategory query)
    {
        return getDataTable(jobCategoryService.selectPage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('hrm:job-category:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(jobCategoryService.getInfo(id));
    }

    @PreAuthorize("@ss.hasPermi('hrm:job-category:add')")
    @Log(title = "职务类别管理", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Validated @RequestBody PositionDtos.JobCategorySaveDTO dto)
    {
        return success(jobCategoryService.create(dto.toEntity(), getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:job-category:edit')")
    @Log(title = "职务类别管理", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Validated @RequestBody PositionDtos.JobCategorySaveDTO dto)
    {
        return success(jobCategoryService.update(dto.toEntity(), getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('hrm:job-category:remove')")
    @Log(title = "职务类别管理", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        jobCategoryService.remove(id, getUserId());
        return success();
    }
}
