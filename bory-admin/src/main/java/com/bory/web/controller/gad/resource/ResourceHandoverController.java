package com.bory.web.controller.gad.resource;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.resource.allocation.constants.ResourceHandoverPermissions;
import com.bory.gad.resource.allocation.dto.ResourceHandoverActionRequest;
import com.bory.gad.resource.allocation.dto.ResourceHandoverQuery;
import com.bory.gad.resource.allocation.dto.ResourceHandoverUpsertRequest;
import com.bory.gad.resource.allocation.service.IResourceHandoverService;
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
 * 办公资源交接接口（GAD-03 批次4C1：gad_resource_handover / line）。
 *
 * <p>流程：DRAFT 草稿维护 → SUBMITTED 提交（记录提交人）→ CONFIRMED 接收确认（确认人不得为提交人，
 * 回写资源管理归属与管理归属关系、写关联分配的 TRANSFER 历史）或 REJECTED 驳回（必须说明原因）；
 * DRAFT/SUBMITTED 允许取消（必须说明原因）。
 */
@RestController
@RequestMapping("/gad/resource/handover")
public class ResourceHandoverController extends BaseController {

    private final IResourceHandoverService handoverService;

    public ResourceHandoverController(IResourceHandoverService handoverService) {
        this.handoverService = handoverService;
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceHandoverPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ResourceHandoverQuery query) {
        return getDataTable(handoverService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceHandoverPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(handoverService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceHandoverPermissions.ADD + "')")
    @Log(title = "资源交接单新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ResourceHandoverUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(handoverService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceHandoverPermissions.EDIT + "')")
    @Log(title = "资源交接单修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ResourceHandoverUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        handoverService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceHandoverPermissions.SUBMIT + "')")
    @Log(title = "资源交接单提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        handoverService.submit(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceHandoverPermissions.CONFIRM + "')")
    @Log(title = "资源交接单接收确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        handoverService.confirm(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceHandoverPermissions.REJECT + "')")
    @Log(title = "资源交接单驳回", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reject")
    public AjaxResult reject(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) ResourceHandoverActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        handoverService.reject(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceHandoverPermissions.CANCEL + "')")
    @Log(title = "资源交接单取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) ResourceHandoverActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        handoverService.cancel(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
