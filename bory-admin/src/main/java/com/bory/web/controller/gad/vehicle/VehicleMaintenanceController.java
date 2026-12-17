package com.bory.web.controller.gad.vehicle;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.vehicle.cost.constants.VehicleMaintenancePermissions;
import com.bory.gad.vehicle.cost.dto.VehicleMaintenanceActionRequest;
import com.bory.gad.vehicle.cost.dto.VehicleMaintenanceFinishRequest;
import com.bory.gad.vehicle.cost.dto.VehicleMaintenanceLineRequest;
import com.bory.gad.vehicle.cost.dto.VehicleMaintenanceQuery;
import com.bory.gad.vehicle.cost.dto.VehicleMaintenanceStartRequest;
import com.bory.gad.vehicle.cost.dto.VehicleMaintenanceUpsertRequest;
import com.bory.gad.vehicle.cost.service.IVehicleMaintenanceService;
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
 * 车辆维修保养单接口（GAD-08 批次3C）。
 *
 * <p>状态流转：REGISTERED → CONFIRMED → IN_PROGRESS → WAITING_ACCEPTANCE → COMPLETED；
 * REGISTERED/CONFIRMED/IN_PROGRESS → CANCELLED；验收人不得与制单人相同。
 */
@RestController
@RequestMapping("/gad/vehicle/maintenance")
public class VehicleMaintenanceController extends BaseController {

    private final IVehicleMaintenanceService maintenanceService;

    public VehicleMaintenanceController(IVehicleMaintenanceService maintenanceService) {
        this.maintenanceService = maintenanceService;
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleMaintenancePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(VehicleMaintenanceQuery query) {
        return getDataTable(maintenanceService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleMaintenancePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(maintenanceService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleMaintenancePermissions.ADD + "')")
    @Log(title = "车辆维修保养单新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody VehicleMaintenanceUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(maintenanceService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleMaintenancePermissions.EDIT + "')")
    @Log(title = "车辆维修保养单修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody VehicleMaintenanceUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        maintenanceService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleMaintenancePermissions.LINE + "')")
    @Log(title = "车辆维修保养单明细维护", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}/lines")
    public AjaxResult replaceLines(@PathVariable("id") Long id,
                                   @RequestParam("companyId") Long companyId,
                                   @RequestBody VehicleMaintenanceLineRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        maintenanceService.replaceLines(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleMaintenancePermissions.CONFIRM + "')")
    @Log(title = "车辆维修保养单确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        maintenanceService.confirm(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleMaintenancePermissions.START + "')")
    @Log(title = "车辆维修保养单开始维修", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/start")
    public AjaxResult start(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestBody(required = false) VehicleMaintenanceStartRequest request,
                            @RequestHeader(value = "Idempotency-Key", required = false)
                            String idempotencyKey) {
        maintenanceService.start(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleMaintenancePermissions.FINISH + "')")
    @Log(title = "车辆维修保养单完工", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/finish")
    public AjaxResult finish(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestBody(required = false) VehicleMaintenanceFinishRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        maintenanceService.finish(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleMaintenancePermissions.ACCEPT + "')")
    @Log(title = "车辆维修保养单验收", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/accept")
    public AjaxResult accept(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        maintenanceService.accept(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleMaintenancePermissions.CANCEL + "')")
    @Log(title = "车辆维修保养单取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestBody(required = false) VehicleMaintenanceActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        maintenanceService.cancel(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
