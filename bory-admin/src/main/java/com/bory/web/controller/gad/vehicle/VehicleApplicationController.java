package com.bory.web.controller.gad.vehicle;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.vehicle.operation.constants.VehicleApplicationPermissions;
import com.bory.gad.vehicle.operation.dto.VehicleActionRequest;
import com.bory.gad.vehicle.operation.dto.VehicleApplicationQuery;
import com.bory.gad.vehicle.operation.dto.VehicleApplicationReviewRequest;
import com.bory.gad.vehicle.operation.dto.VehicleApplicationUpsertRequest;
import com.bory.gad.vehicle.operation.service.IVehicleApplicationService;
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
 * 公务用车申请接口（GAD-08 批次3B）。
 *
 * <p>状态流转：DRAFT → SUBMITTED → UNDER_REVIEW → APPROVED / REJECTED；审核 RETURNED 退回 DRAFT；
 * 审核通过派车后 DISPATCHED → COMPLETED。申请人不得审核自己的申请，撤回仅限申请人本人。
 */
@RestController
@RequestMapping("/gad/vehicle/application")
public class VehicleApplicationController extends BaseController {

    private final IVehicleApplicationService applicationService;

    public VehicleApplicationController(IVehicleApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleApplicationPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(VehicleApplicationQuery query) {
        return getDataTable(applicationService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleApplicationPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(applicationService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleApplicationPermissions.ADD + "')")
    @Log(title = "用车申请新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody VehicleApplicationUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(applicationService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleApplicationPermissions.EDIT + "')")
    @Log(title = "用车申请修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody VehicleApplicationUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        applicationService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleApplicationPermissions.SUBMIT + "')")
    @Log(title = "用车申请提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        applicationService.submit(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleApplicationPermissions.REVIEW + "')")
    @Log(title = "用车申请审核", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/review")
    public AjaxResult review(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestBody VehicleApplicationReviewRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        applicationService.review(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleApplicationPermissions.WITHDRAW + "')")
    @Log(title = "用车申请撤回", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/withdraw")
    public AjaxResult withdraw(@PathVariable("id") Long id,
                               @RequestParam("companyId") Long companyId,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        applicationService.withdraw(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleApplicationPermissions.CANCEL + "')")
    @Log(title = "用车申请取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestBody(required = false) VehicleActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        applicationService.cancel(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
