package com.bory.web.controller.gad.resource;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.resource.category.constants.ResourceCategoryTemplatePermissions;
import com.bory.gad.resource.category.dto.ResourceCategoryTemplateQuery;
import com.bory.gad.resource.category.dto.ResourceCategoryTemplateUpsertRequest;
import com.bory.gad.resource.category.dto.ResourceStatusRequest;
import com.bory.gad.resource.category.service.IResourceCategoryTemplateService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 分类与属性模板绑定接口（GAD-03 批次4A）。
 */
@RestController
@RequestMapping("/gad/resource/category-template")
public class ResourceCategoryTemplateController extends BaseController {

    private final IResourceCategoryTemplateService categoryTemplateService;

    public ResourceCategoryTemplateController(IResourceCategoryTemplateService categoryTemplateService) {
        this.categoryTemplateService = categoryTemplateService;
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceCategoryTemplatePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ResourceCategoryTemplateQuery query) {
        return getDataTable(categoryTemplateService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceCategoryTemplatePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id) {
        return AjaxResult.success(categoryTemplateService.detail(id));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceCategoryTemplatePermissions.ADD + "')")
    @Log(title = "分类模板绑定新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ResourceCategoryTemplateUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(categoryTemplateService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceCategoryTemplatePermissions.EDIT + "')")
    @Log(title = "分类模板绑定修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ResourceCategoryTemplateUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        categoryTemplateService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceCategoryTemplatePermissions.STATUS + "')")
    @Log(title = "分类模板绑定状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestBody(required = false) ResourceStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        categoryTemplateService.changeStatus(id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
