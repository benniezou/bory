package com.bory.web.controller.gad.supply;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.dto.ItemCategoryUpsertRequest;
import com.bory.gad.purchase.service.ItemCategoryService;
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
 * 行政物品分类接口（GAD-02.1.1 §3）。
 *
 * <p>独立基路径 `/gad/supply/item-category`，不挂在 `/gad/supply/item/{id}` 下：
 * 后者已有 `/{id}` 通配，再挂子路径会和 `{id}` 抢匹配。
 */
@RestController
@RequestMapping("/gad/supply/item-category")
public class SupplyItemCategoryController extends BaseController {

    private final ItemCategoryService categoryService;

    public SupplyItemCategoryController(ItemCategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.CATEGORY_LIST + "')")
    @GetMapping("/tree")
    public AjaxResult tree(@RequestParam("companyId") Long companyId,
                           @RequestParam(value = "status", required = false) String status) {
        return AjaxResult.success(categoryService.tree(companyId, status));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.CATEGORY_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(categoryService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.CATEGORY_ADD + "')")
    @Log(title = "行政物品分类新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ItemCategoryUpsertRequest request) {
        return AjaxResult.success(categoryService.create(request));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.CATEGORY_EDIT + "')")
    @Log(title = "行政物品分类修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id, @RequestBody ItemCategoryUpsertRequest request) {
        request.setId(id);
        categoryService.update(request);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.CATEGORY_ENABLE + "')")
    @Log(title = "行政物品分类启停", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam("companyId") Long companyId,
                                   @RequestParam("status") String status,
                                   @RequestParam("version") Integer version,
                                   @RequestParam(value = "reason", required = false) String reason) {
        categoryService.changeStatus(companyId, id, status, version, reason);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.CATEGORY_REMOVE + "')")
    @Log(title = "行政物品分类删除", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        categoryService.remove(companyId, id);
        return AjaxResult.success();
    }
}
