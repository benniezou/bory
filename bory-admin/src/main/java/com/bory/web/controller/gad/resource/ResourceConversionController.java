package com.bory.web.controller.gad.resource;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.resource.archive.constants.ResourceConversionPermissions;
import com.bory.gad.resource.archive.dto.ResourceConversionActionRequest;
import com.bory.gad.resource.archive.dto.ResourceConversionQuery;
import com.bory.gad.resource.archive.dto.ResourceConversionUpsertRequest;
import com.bory.gad.resource.archive.service.IResourceConversionService;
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
 * 资源管理形态转换接口（GAD-03 批次4B：gad_resource_conversion / line）。
 *
 * <p>流程：DRAFT 草稿 → SUBMITTED 提交 → APPROVED/REJECTED 审核（审核人不得为制单人）→
 * COMPLETED 完成（保留来源档案并生成目标资源）或 CANCELLED 取消。
 */
@RestController
@RequestMapping("/gad/resource/conversion")
public class ResourceConversionController extends BaseController {

    private final IResourceConversionService conversionService;

    public ResourceConversionController(IResourceConversionService conversionService) {
        this.conversionService = conversionService;
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceConversionPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ResourceConversionQuery query) {
        return getDataTable(conversionService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceConversionPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(conversionService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceConversionPermissions.ADD + "')")
    @Log(title = "资源转换单新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ResourceConversionUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(conversionService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceConversionPermissions.EDIT + "')")
    @Log(title = "资源转换单修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ResourceConversionUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        conversionService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceConversionPermissions.SUBMIT + "')")
    @Log(title = "资源转换单提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        conversionService.submit(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceConversionPermissions.REVIEW + "')")
    @Log(title = "资源转换单审核", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/review")
    public AjaxResult review(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) ResourceConversionActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        conversionService.review(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceConversionPermissions.COMPLETE + "')")
    @Log(title = "资源转换单完成", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/complete")
    public AjaxResult complete(@PathVariable("id") Long id,
                               @RequestParam(value = "companyId", required = false) Long companyId,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        return AjaxResult.success(conversionService.complete(companyId, id, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceConversionPermissions.CANCEL + "')")
    @Log(title = "资源转换单取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) ResourceConversionActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        conversionService.cancel(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
