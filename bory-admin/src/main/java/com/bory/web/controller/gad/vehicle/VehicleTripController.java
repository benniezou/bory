package com.bory.web.controller.gad.vehicle;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.vehicle.operation.constants.VehicleTripPermissions;
import com.bory.gad.vehicle.operation.dto.VehicleTripDepartRequest;
import com.bory.gad.vehicle.operation.dto.VehicleTripQuery;
import com.bory.gad.vehicle.operation.dto.VehicleTripReturnRequest;
import com.bory.gad.vehicle.operation.dto.VehicleTripStopInput;
import com.bory.gad.vehicle.operation.dto.VehicleTripUpsertRequest;
import com.bory.gad.vehicle.operation.service.IVehicleTripService;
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

import java.util.List;

/**
 * 车辆行程接口（GAD-08 批次3B）。
 *
 * <p>状态流转：PREPARED → DEPARTED（登记出车，联动计量）→ RETURNED（登记收车，联动计量）→ COMPLETED；
 * PREPARED → CANCELLED。PREPARED/DEPARTED 可整体替换停靠点。
 */
@RestController
@RequestMapping("/gad/vehicle/trip")
public class VehicleTripController extends BaseController {

    private final IVehicleTripService tripService;

    public VehicleTripController(IVehicleTripService tripService) {
        this.tripService = tripService;
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleTripPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(VehicleTripQuery query) {
        return getDataTable(tripService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleTripPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(tripService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleTripPermissions.ADD + "')")
    @Log(title = "车辆行程新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody VehicleTripUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(tripService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleTripPermissions.EDIT + "')")
    @Log(title = "车辆行程修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody VehicleTripUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        tripService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleTripPermissions.STOP + "')")
    @Log(title = "车辆行程停靠点维护", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}/stops")
    public AjaxResult replaceStops(@PathVariable("id") Long id,
                                   @RequestParam("companyId") Long companyId,
                                   @RequestBody(required = false) List<VehicleTripStopInput> stops,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        tripService.replaceStops(companyId, id, stops, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleTripPermissions.DEPART + "')")
    @Log(title = "车辆行程登记出车", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/depart")
    public AjaxResult depart(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestBody(required = false) VehicleTripDepartRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        tripService.depart(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleTripPermissions.RETURN + "')")
    @Log(title = "车辆行程登记收车", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/return")
    public AjaxResult returnTrip(@PathVariable("id") Long id,
                                 @RequestParam("companyId") Long companyId,
                                 @RequestBody(required = false) VehicleTripReturnRequest request,
                                 @RequestHeader(value = "Idempotency-Key", required = false)
                                 String idempotencyKey) {
        tripService.returnTrip(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleTripPermissions.COMPLETE + "')")
    @Log(title = "车辆行程完成", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/complete")
    public AjaxResult complete(@PathVariable("id") Long id,
                               @RequestParam("companyId") Long companyId,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        tripService.complete(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleTripPermissions.CANCEL + "')")
    @Log(title = "车辆行程取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        tripService.cancel(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }
}
