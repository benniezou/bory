package com.bory.web.controller.gad.resource;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.resource.category.constants.ResourceAttributeFieldPermissions;
import com.bory.gad.resource.category.dto.ResourceAttributeFieldQuery;
import com.bory.gad.resource.category.dto.ResourceAttributeFieldUpsertRequest;
import com.bory.gad.resource.category.dto.ResourceStatusRequest;
import com.bory.gad.resource.category.service.IResourceAttributeFieldService;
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
 * 属性字段配置接口（GAD-03 批次4A）。
 */
@RestController
@RequestMapping("/gad/resource/attribute-field")
public class ResourceAttributeFieldController extends BaseController {

    private final IResourceAttributeFieldService fieldService;

    public ResourceAttributeFieldController(IResourceAttributeFieldService fieldService) {
        this.fieldService = fieldService;
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceAttributeFieldPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ResourceAttributeFieldQuery query) {
        return getDataTable(fieldService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceAttributeFieldPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id) {
        return AjaxResult.success(fieldService.detail(id));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceAttributeFieldPermissions.ADD + "')")
    @Log(title = "属性字段新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ResourceAttributeFieldUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(fieldService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceAttributeFieldPermissions.EDIT + "')")
    @Log(title = "属性字段修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ResourceAttributeFieldUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        fieldService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceAttributeFieldPermissions.STATUS + "')")
    @Log(title = "属性字段状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestBody(required = false) ResourceStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        fieldService.changeStatus(id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
