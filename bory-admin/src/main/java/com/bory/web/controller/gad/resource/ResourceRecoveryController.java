package com.bory.web.controller.gad.resource;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.resource.allocation.constants.ResourceRecoveryPermissions;
import com.bory.gad.resource.allocation.dto.ResourceRecoveryActionRequest;
import com.bory.gad.resource.allocation.dto.ResourceRecoveryQuery;
import com.bory.gad.resource.allocation.dto.ResourceRecoveryUpsertRequest;
import com.bory.gad.resource.allocation.service.IResourceRecoveryService;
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
 * 办公资源回收接口（GAD-03 批次4C1：gad_resource_recovery）。
 *
 * <p>流程：DRAFT 草稿维护 → SUBMITTED 提交 → CONFIRMED 确认（回收资源为 AVAILABLE/UNASSIGNED/UNASSIGNED，
 * 关联的生效分配同步召回并写分配历史、可选更新存放地点并写地点历史）或 REJECTED 驳回（必须说明原因）；
 * DRAFT/SUBMITTED 允许取消（必须说明原因）。
 */
@RestController
@RequestMapping("/gad/resource/recovery")
public class ResourceRecoveryController extends BaseController {

    private final IResourceRecoveryService recoveryService;

    public ResourceRecoveryController(IResourceRecoveryService recoveryService) {
        this.recoveryService = recoveryService;
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceRecoveryPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ResourceRecoveryQuery query) {
        return getDataTable(recoveryService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceRecoveryPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(recoveryService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceRecoveryPermissions.ADD + "')")
    @Log(title = "资源回收记录新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ResourceRecoveryUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(recoveryService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceRecoveryPermissions.EDIT + "')")
    @Log(title = "资源回收记录修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ResourceRecoveryUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        recoveryService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceRecoveryPermissions.SUBMIT + "')")
    @Log(title = "资源回收记录提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        recoveryService.submit(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceRecoveryPermissions.CONFIRM + "')")
    @Log(title = "资源回收记录确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        recoveryService.confirm(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceRecoveryPermissions.REJECT + "')")
    @Log(title = "资源回收记录驳回", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reject")
    public AjaxResult reject(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) ResourceRecoveryActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        recoveryService.reject(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceRecoveryPermissions.CANCEL + "')")
    @Log(title = "资源回收记录取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) ResourceRecoveryActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        recoveryService.cancel(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
