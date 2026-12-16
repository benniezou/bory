package com.bory.web.controller.gad.visitor;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.gad.visitor.constants.VisitorPermissions;
import com.bory.gad.visitor.dto.VisitorCategoryRequest;
import com.bory.gad.visitor.service.VisitorCategoryService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * GAD-05.1 访客分类字典接口。
 */
@RestController
@RequestMapping("/gad/visitor/category")
public class VisitorCategoryController extends BaseController {

    private final VisitorCategoryService categoryService;

    public VisitorCategoryController(VisitorCategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.PROFILE_LIST + "')")
    @GetMapping("/list")
    public AjaxResult list(@RequestParam("companyId") Long companyId,
                           @RequestParam(value = "status", required = false) String status,
                           @RequestParam(value = "keyword", required = false) String keyword) {
        return AjaxResult.success(categoryService.list(companyId, status, keyword));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.CATEGORY_MANAGE + "')")
    @Log(title = "访客分类新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody VisitorCategoryRequest request) {
        return AjaxResult.success(categoryService.create(request));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.CATEGORY_MANAGE + "')")
    @Log(title = "访客分类修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody VisitorCategoryRequest request) {
        categoryService.update(id, request);
        return AjaxResult.success();
    }
}
