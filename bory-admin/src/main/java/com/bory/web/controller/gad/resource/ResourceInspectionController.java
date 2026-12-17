package com.bory.web.controller.gad.resource;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.resource.usage.constants.ResourceInspectionPermissions;
import com.bory.gad.resource.usage.dto.ResourceInspectionActionRequest;
import com.bory.gad.resource.usage.dto.ResourceInspectionQuery;
import com.bory.gad.resource.usage.dto.ResourceInspectionUpsertRequest;
import com.bory.gad.resource.usage.service.IResourceInspectionService;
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
 * 办公资源检查记录接口（GAD-03 批次4D：gad_resource_inspection）。
 *
 * <p>检查记录创建即完成（status 固定 COMPLETED，检查结果必填，FAIL/CONDITIONAL 必填检查发现）；
 * 未取消记录允许修改（status 不变），已取消记录禁止修改与重复取消。
 */
@RestController
@RequestMapping("/gad/resource/inspection")
public class ResourceInspectionController extends BaseController {

    private final IResourceInspectionService inspectionService;

    public ResourceInspectionController(IResourceInspectionService inspectionService) {
        this.inspectionService = inspectionService;
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceInspectionPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ResourceInspectionQuery query) {
        return getDataTable(inspectionService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceInspectionPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(inspectionService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceInspectionPermissions.ADD + "')")
    @Log(title = "办公资源检查新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ResourceInspectionUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(inspectionService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceInspectionPermissions.EDIT + "')")
    @Log(title = "办公资源检查修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ResourceInspectionUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        inspectionService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceInspectionPermissions.CANCEL + "')")
    @Log(title = "办公资源检查取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) ResourceInspectionActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        inspectionService.cancel(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
