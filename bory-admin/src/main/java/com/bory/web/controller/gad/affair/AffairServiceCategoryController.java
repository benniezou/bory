package com.bory.web.controller.gad.affair;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.affair.catalog.constants.ServiceCatalogPermissions;
import com.bory.gad.affair.catalog.dto.ServiceCatalogActionRequest;
import com.bory.gad.affair.catalog.dto.ServiceCategoryQuery;
import com.bory.gad.affair.catalog.dto.ServiceCategoryUpsertRequest;
import com.bory.gad.affair.catalog.service.IServiceCategoryService;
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
 * 行政服务分类接口（GAD-09.1）。
 *
 * <p>分类编码同公司唯一，category_path 由服务端生成；通过 enable/disable 独立启停并 CAS 校验。
 */
@RestController
@RequestMapping("/gad/affair/service-category")
public class AffairServiceCategoryController extends BaseController {

    private final IServiceCategoryService categoryService;

    public AffairServiceCategoryController(IServiceCategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @PreAuthorize("@ss.hasPermi('" + ServiceCatalogPermissions.CATEGORY_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ServiceCategoryQuery query) {
        return getDataTable(categoryService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ServiceCatalogPermissions.CATEGORY_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(categoryService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ServiceCatalogPermissions.CATEGORY_ADD + "')")
    @Log(title = "行政服务分类新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ServiceCategoryUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(categoryService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ServiceCatalogPermissions.CATEGORY_EDIT + "')")
    @Log(title = "行政服务分类修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ServiceCategoryUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        request.setId(id);
        categoryService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ServiceCatalogPermissions.CATEGORY_STATUS + "')")
    @Log(title = "行政服务分类启用", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/enable")
    public AjaxResult enable(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestBody(required = false) ServiceCatalogActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        categoryService.enable(companyId, id, reasonOf(request), idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ServiceCatalogPermissions.CATEGORY_STATUS + "')")
    @Log(title = "行政服务分类停用", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/disable")
    public AjaxResult disable(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestBody(required = false) ServiceCatalogActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        categoryService.disable(companyId, id, reasonOf(request), idempotencyKey);
        return AjaxResult.success();
    }

    private static String reasonOf(ServiceCatalogActionRequest request) {
        if (request == null) {
            return null;
        }
        return request.getReason() != null ? request.getReason() : request.getComment();
    }
}
