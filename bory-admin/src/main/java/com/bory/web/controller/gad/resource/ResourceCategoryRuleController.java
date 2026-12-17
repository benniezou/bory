package com.bory.web.controller.gad.resource;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.resource.category.constants.ResourceCategoryRulePermissions;
import com.bory.gad.resource.category.dto.ResourceCategoryRuleQuery;
import com.bory.gad.resource.category.dto.ResourceCategoryRuleUpsertRequest;
import com.bory.gad.resource.category.dto.ResourceStatusRequest;
import com.bory.gad.resource.category.service.IResourceCategoryRuleService;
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
 * 分类业务规则接口（GAD-03 批次4A）。
 *
 * <p>规则配置按版本化 JSON 保存，每次变更写入历史；启用中规则不可直接修改。
 */
@RestController
@RequestMapping("/gad/resource/category-rule")
public class ResourceCategoryRuleController extends BaseController {

    private final IResourceCategoryRuleService ruleService;

    public ResourceCategoryRuleController(IResourceCategoryRuleService ruleService) {
        this.ruleService = ruleService;
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceCategoryRulePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ResourceCategoryRuleQuery query) {
        return getDataTable(ruleService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceCategoryRulePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id) {
        return AjaxResult.success(ruleService.detail(id));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceCategoryRulePermissions.ADD + "')")
    @Log(title = "分类业务规则新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ResourceCategoryRuleUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(ruleService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceCategoryRulePermissions.EDIT + "')")
    @Log(title = "分类业务规则修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ResourceCategoryRuleUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        ruleService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceCategoryRulePermissions.STATUS + "')")
    @Log(title = "分类业务规则状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestBody(required = false) ResourceStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        ruleService.changeStatus(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceCategoryRulePermissions.HISTORY + "')")
    @GetMapping("/{id}/history")
    public AjaxResult history(@PathVariable("id") Long id) {
        return AjaxResult.success(ruleService.history(id));
    }
}
