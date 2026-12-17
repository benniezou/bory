package com.bory.web.controller.gad.resource;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.resource.category.constants.ResourceAttributeTemplatePermissions;
import com.bory.gad.resource.category.dto.ResourceAttributeTemplateQuery;
import com.bory.gad.resource.category.dto.ResourceAttributeTemplateUpsertRequest;
import com.bory.gad.resource.category.dto.ResourceStatusRequest;
import com.bory.gad.resource.category.service.IResourceAttributeTemplateService;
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
 * 属性模板配置接口（GAD-03 批次4A）。
 */
@RestController
@RequestMapping("/gad/resource/attribute-template")
public class ResourceAttributeTemplateController extends BaseController {

    private final IResourceAttributeTemplateService templateService;

    public ResourceAttributeTemplateController(IResourceAttributeTemplateService templateService) {
        this.templateService = templateService;
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceAttributeTemplatePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ResourceAttributeTemplateQuery query) {
        return getDataTable(templateService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceAttributeTemplatePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(templateService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceAttributeTemplatePermissions.ADD + "')")
    @Log(title = "属性模板新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ResourceAttributeTemplateUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(templateService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceAttributeTemplatePermissions.EDIT + "')")
    @Log(title = "属性模板修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ResourceAttributeTemplateUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        templateService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceAttributeTemplatePermissions.STATUS + "')")
    @Log(title = "属性模板状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam(value = "companyId", required = false) Long companyId,
                                   @RequestBody(required = false) ResourceStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        templateService.changeStatus(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
