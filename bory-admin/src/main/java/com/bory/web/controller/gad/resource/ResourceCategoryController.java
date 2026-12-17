package com.bory.web.controller.gad.resource;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.resource.category.constants.ResourceCategoryPermissions;
import com.bory.gad.resource.category.dto.ResourceCategoryQuery;
import com.bory.gad.resource.category.dto.ResourceCategoryRollbackRequest;
import com.bory.gad.resource.category.dto.ResourceCategoryUpsertRequest;
import com.bory.gad.resource.category.dto.ResourceStatusRequest;
import com.bory.gad.resource.category.service.IResourceCategoryService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 办公资源分类配置接口（GAD-03 批次4A）。
 *
 * <p>分类树最多五级，编码全局唯一；GROUP 级公司为空，COMPANY 级按 companyId 隔离；
 * 版本历史与生命周期记录仅追加，回退通过生成新版本实现。
 */
@RestController
@RequestMapping("/gad/resource/category")
public class ResourceCategoryController extends BaseController {

    private final IResourceCategoryService categoryService;

    public ResourceCategoryController(IResourceCategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceCategoryPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ResourceCategoryQuery query) {
        return getDataTable(categoryService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceCategoryPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(categoryService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceCategoryPermissions.ADD + "')")
    @Log(title = "资源分类新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ResourceCategoryUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(categoryService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceCategoryPermissions.EDIT + "')")
    @Log(title = "资源分类修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ResourceCategoryUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        categoryService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceCategoryPermissions.STATUS + "')")
    @Log(title = "资源分类状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestBody(required = false) ResourceStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        categoryService.changeStatus(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceCategoryPermissions.VERSION + "')")
    @GetMapping("/{id}/versions")
    public AjaxResult versions(@PathVariable("id") Long id,
                               @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(categoryService.versions(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceCategoryPermissions.LIFECYCLE + "')")
    @GetMapping("/{id}/lifecycle")
    public AjaxResult lifecycle(@PathVariable("id") Long id,
                                @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(categoryService.lifecycle(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceCategoryPermissions.LIFECYCLE + "')")
    @Log(title = "资源分类版本回退", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/rollback")
    public AjaxResult rollback(@PathVariable("id") Long id,
                               @RequestParam(value = "companyId", required = false) Long companyId,
                               @RequestBody ResourceCategoryRollbackRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        categoryService.rollback(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
