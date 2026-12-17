package com.bory.web.controller.gad.resource;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.resource.usage.constants.ResourceBookingPermissions;
import com.bory.gad.resource.usage.dto.ResourceBookingActionRequest;
import com.bory.gad.resource.usage.dto.ResourceBookingQuery;
import com.bory.gad.resource.usage.dto.ResourceBookingUpsertRequest;
import com.bory.gad.resource.usage.service.IResourceBookingService;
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
 * 共享办公资源预约接口（GAD-03 批次4D：gad_resource_booking）。
 *
 * <p>流程：DRAFT → SUBMITTED（仅申请人）→ CONFIRMED/REJECTED（确认人不得为申请人，确认校验时段冲突）→
 * IN_USE（签到）→ COMPLETED（签退）；CONFIRMED 可标记 NO_SHOW；DRAFT/SUBMITTED/CONFIRMED 可取消。
 */
@RestController
@RequestMapping("/gad/resource/booking")
public class ResourceBookingController extends BaseController {

    private final IResourceBookingService bookingService;

    public ResourceBookingController(IResourceBookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceBookingPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(ResourceBookingQuery query) {
        return getDataTable(bookingService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceBookingPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(bookingService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceBookingPermissions.ADD + "')")
    @Log(title = "资源共享预约新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody ResourceBookingUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(bookingService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceBookingPermissions.EDIT + "')")
    @Log(title = "资源共享预约修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody ResourceBookingUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        bookingService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceBookingPermissions.SUBMIT + "')")
    @Log(title = "资源共享预约提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        bookingService.submit(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceBookingPermissions.CONFIRM + "')")
    @Log(title = "资源共享预约确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        bookingService.confirm(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceBookingPermissions.REJECT + "')")
    @Log(title = "资源共享预约驳回", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reject")
    public AjaxResult reject(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) ResourceBookingActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        bookingService.reject(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceBookingPermissions.CHECKIN + "')")
    @Log(title = "资源共享预约签到", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/checkin")
    public AjaxResult checkin(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        bookingService.checkin(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceBookingPermissions.CHECKOUT + "')")
    @Log(title = "资源共享预约签退", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/checkout")
    public AjaxResult checkout(@PathVariable("id") Long id,
                               @RequestParam(value = "companyId", required = false) Long companyId,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        bookingService.checkout(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceBookingPermissions.CANCEL + "')")
    @Log(title = "资源共享预约取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) ResourceBookingActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        bookingService.cancel(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + ResourceBookingPermissions.NOSHOW + "')")
    @Log(title = "资源共享预约爽约登记", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/noshow")
    public AjaxResult noshow(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        bookingService.noshow(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }
}
