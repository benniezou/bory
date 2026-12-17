package com.bory.web.controller.gad.resource;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.resource.allocation.constants.ResourceAllocationApplicationPermissions;
import com.bory.gad.resource.allocation.dto.ResourceAllocationApplicationActionRequest;
import com.bory.gad.resource.allocation.dto.ResourceAllocationApplicationConfirmRequest;
import com.bory.gad.resource.allocation.dto.ResourceAllocationApplicationQuery;
import com.bory.gad.resource.allocation.dto.ResourceAllocationApplicationReviewRequest;
import com.bory.gad.resource.allocation.dto.ResourceAllocationApplicationUpsertRequest;
import com.bory.gad.resource.allocation.service.IResourceAllocationApplicationService;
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
 * 办公资源分配申请接口（GAD-03 批次4C1：gad_resource_allocation_application / line）。
 *
 * <p>流程：DRAFT/RETURNED 草稿维护 → SUBMITTED 提交 → APPROVED/REJECTED/RETURNED 审核（审核人不得为申请人或制单人）→
 * CONFIRMED 交付确认（生成正式分配关系、共享部门与分配历史，确认人不得为审核人）；SUBMITTED 可由申请人撤回，取消由申请人或制单人发起。
 */
@RestController
@RequestMapping("/gad/resource/allocation-application")
public class ResourceAllocationApplicationController extends BaseController {

    private final IResourceAllocationApplicationService applicationService;

    public ResourceAllocationApplicationController(
            IResourceAllocationApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceAllocationApplicationPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ResourceAllocationApplicationQuery query) {
        return getDataTable(applicationService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceAllocationApplicationPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(applicationService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceAllocationApplicationPermissions.ADD + "')")
    @Log(title = "资源分配申请新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ResourceAllocationApplicationUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(applicationService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceAllocationApplicationPermissions.EDIT + "')")
    @Log(title = "资源分配申请修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ResourceAllocationApplicationUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        applicationService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceAllocationApplicationPermissions.SUBMIT + "')")
    @Log(title = "资源分配申请提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        applicationService.submit(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceAllocationApplicationPermissions.REVIEW + "')")
    @Log(title = "资源分配申请审核", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/review")
    public AjaxResult review(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody ResourceAllocationApplicationReviewRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        applicationService.review(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceAllocationApplicationPermissions.CONFIRM + "')")
    @Log(title = "资源分配申请交付确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestBody(required = false) ResourceAllocationApplicationConfirmRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        applicationService.confirm(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceAllocationApplicationPermissions.WITHDRAW + "')")
    @Log(title = "资源分配申请撤回", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/withdraw")
    public AjaxResult withdraw(@PathVariable("id") Long id,
                               @RequestParam(value = "companyId", required = false) Long companyId,
                               @RequestBody(required = false) ResourceAllocationApplicationActionRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        applicationService.withdraw(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceAllocationApplicationPermissions.CANCEL + "')")
    @Log(title = "资源分配申请取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) ResourceAllocationApplicationActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        applicationService.cancel(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
