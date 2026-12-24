package com.bory.web.controller.gad.resource;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.resource.category.constants.ResourceCategoryAttributePermissions;
import com.bory.gad.resource.category.dto.ResourceCategoryAttributeQuery;
import com.bory.gad.resource.category.dto.ResourceCategoryAttributeUpsertRequest;
import com.bory.gad.resource.category.dto.ResourceStatusRequest;
import com.bory.gad.resource.category.service.IResourceCategoryAttributeService;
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
 * 分类专属属性配置接口（GAD-03 批次4A）。
 */
@RestController
@RequestMapping("/gad/resource/category-attribute")
public class ResourceCategoryAttributeController extends BaseController {

    private final IResourceCategoryAttributeService categoryAttributeService;

    public ResourceCategoryAttributeController(IResourceCategoryAttributeService categoryAttributeService) {
        this.categoryAttributeService = categoryAttributeService;
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceCategoryAttributePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ResourceCategoryAttributeQuery query) {
        return getDataTable(categoryAttributeService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceCategoryAttributePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id) {
        return AjaxResult.success(categoryAttributeService.detail(id));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceCategoryAttributePermissions.ADD + "')")
    @Log(title = "分类专属属性新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ResourceCategoryAttributeUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(categoryAttributeService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceCategoryAttributePermissions.EDIT + "')")
    @Log(title = "分类专属属性修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ResourceCategoryAttributeUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        categoryAttributeService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceCategoryAttributePermissions.STATUS + "')")
    @Log(title = "分类专属属性状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestBody(required = false) ResourceStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        categoryAttributeService.changeStatus(id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
