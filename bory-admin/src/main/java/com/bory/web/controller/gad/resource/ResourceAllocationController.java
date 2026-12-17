package com.bory.web.controller.gad.resource;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.resource.allocation.constants.ResourceAllocationPermissions;
import com.bory.gad.resource.allocation.dto.ResourceAllocationActionRequest;
import com.bory.gad.resource.allocation.dto.ResourceAllocationHistoryQuery;
import com.bory.gad.resource.allocation.dto.ResourceAllocationQuery;
import com.bory.gad.resource.allocation.service.IResourceAllocationService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 办公资源正式分配关系接口（GAD-03 批次4C1：gad_resource_allocation / department / allocation_history）。
 *
 * <p>正式分配关系由分配申请交付确认生成；支持结束（CLOSED）、召回（RECALLED）、标记过期（EXPIRED），
 * 均必须说明原因，并可按资源/分配单分页查询分配历史。
 */
@RestController
@RequestMapping("/gad/resource/allocation")
public class ResourceAllocationController extends BaseController {

    private final IResourceAllocationService allocationService;

    public ResourceAllocationController(IResourceAllocationService allocationService) {
        this.allocationService = allocationService;
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceAllocationPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ResourceAllocationQuery query) {
        return getDataTable(allocationService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceAllocationPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(allocationService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceAllocationPermissions.END + "')")
    @Log(title = "资源分配关系结束", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/end")
    public AjaxResult end(@PathVariable("id") Long id,
                          @RequestParam(value = "companyId", required = false) Long companyId,
                          @RequestBody(required = false) ResourceAllocationActionRequest request,
                          @RequestHeader(value = "Idempotency-Key", required = false)
                          String idempotencyKey) {
        allocationService.end(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceAllocationPermissions.RECALL + "')")
    @Log(title = "资源分配关系召回", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/recall")
    public AjaxResult recall(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) ResourceAllocationActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        allocationService.recall(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceAllocationPermissions.EXPIRE + "')")
    @Log(title = "资源分配关系标记过期", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/expire")
    public AjaxResult expire(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) ResourceAllocationActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        allocationService.expire(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceAllocationPermissions.HISTORY + "')")
    @GetMapping("/history")
    public TableDataInfo history(ResourceAllocationHistoryQuery query) {
        return getDataTable(allocationService.history(query));
    }
}
