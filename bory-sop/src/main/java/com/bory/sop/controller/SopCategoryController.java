package com.bory.sop.controller;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.common.utils.SecurityUtils;
import com.bory.sop.domain.SopCategory;
import com.bory.sop.service.ISopCategoryService;

/**
 * SOP 分类目录（§3.1.1）：同父同名防护在 Service 层；树结构由前端按 parentId 组装。
 */
@RestController
@RequestMapping("/sop/category")
public class SopCategoryController extends BaseController
{
    private final ISopCategoryService categoryService;

    public SopCategoryController(ISopCategoryService categoryService)
    {
        this.categoryService = categoryService;
    }

    @PreAuthorize("@ss.hasPermi('sop:standard:list')")
    @GetMapping("/list")
    public AjaxResult list(SopCategory query)
    {
        List<SopCategory> list = categoryService.list(query);
        return AjaxResult.success(list);
    }

    @PreAuthorize("@ss.hasPermi('sop:standard:query')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id)
    {
        return AjaxResult.success(categoryService.getInfo(id));
    }

    @PreAuthorize("@ss.hasPermi('sop:standard:add')")
    @Log(title = "SOP分类", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody SopCategory category)
    {
        return AjaxResult.success(categoryService.save(category, SecurityUtils.getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('sop:standard:edit')")
    @Log(title = "SOP分类", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody SopCategory category)
    {
        categoryService.update(category, SecurityUtils.getUserId());
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('sop:standard:edit')")
    @Log(title = "SOP分类", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable("id") Long id)
    {
        categoryService.remove(id, SecurityUtils.getUserId());
        return AjaxResult.success();
    }
}
