package com.bory.web.controller.gad.vehicle;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.vehicle.safety.constants.VehicleViolationPermissions;
import com.bory.gad.vehicle.safety.dto.VehicleViolationActionRequest;
import com.bory.gad.vehicle.safety.dto.VehicleViolationQuery;
import com.bory.gad.vehicle.safety.dto.VehicleViolationUpsertRequest;
import com.bory.gad.vehicle.safety.service.IVehicleViolationService;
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
 * 车辆违章记录接口（GAD-08 批次3C）。
 *
 * <p>状态流转：UNPROCESSED → PROCESSING → COMPLETED；UNPROCESSED/PROCESSING → DISPUTED；
 * UNPROCESSED/PROCESSING/DISPUTED → CANCELLED。
 */
@RestController
@RequestMapping("/gad/vehicle/violation")
public class VehicleViolationController extends BaseController {

    private final IVehicleViolationService violationService;

    public VehicleViolationController(IVehicleViolationService violationService) {
        this.violationService = violationService;
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleViolationPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(VehicleViolationQuery query) {
        return getDataTable(violationService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleViolationPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(violationService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleViolationPermissions.ADD + "')")
    @Log(title = "车辆违章记录新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody VehicleViolationUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(violationService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleViolationPermissions.EDIT + "')")
    @Log(title = "车辆违章记录修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody VehicleViolationUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        violationService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleViolationPermissions.HANDLE + "')")
    @Log(title = "车辆违章处理", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/handle")
    public AjaxResult handle(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestBody(required = false) VehicleViolationActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        violationService.handle(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleViolationPermissions.DISPUTE + "')")
    @Log(title = "车辆违章申诉", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/dispute")
    public AjaxResult dispute(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestBody(required = false) VehicleViolationActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        violationService.dispute(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleViolationPermissions.COMPLETE + "')")
    @Log(title = "车辆违章完成", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/complete")
    public AjaxResult complete(@PathVariable("id") Long id,
                               @RequestParam("companyId") Long companyId,
                               @RequestBody(required = false) VehicleViolationActionRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        violationService.complete(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleViolationPermissions.CANCEL + "')")
    @Log(title = "车辆违章取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestBody(required = false) VehicleViolationActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        violationService.cancel(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
