package com.bory.web.controller.gad.visitor;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.visitor.constants.VisitorPermissions;
import com.bory.gad.visitor.dto.VehicleParkingRequest;
import com.bory.gad.visitor.dto.VehicleQuery;
import com.bory.gad.visitor.dto.VehicleRequest;
import com.bory.gad.visitor.service.VisitorVehicleService;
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
 * GAD-05.9 访客车辆与停车登记接口。
 *
 * <p>车辆登记、入场、离场、停车登记各走各的端点，没有通用改状态入口；
 * 创建要求 Idempotency-Key 请求头，companyId 一律必传且服务端只做范围收窄。
 */
@RestController
@RequestMapping("/gad/visitor/vehicle")
public class VisitorVehicleController extends BaseController {

    private final VisitorVehicleService vehicleService;

    public VisitorVehicleController(VisitorVehicleService vehicleService) {
        this.vehicleService = vehicleService;
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VEHICLE_QUERY + "')")
    @GetMapping("/list")
    public TableDataInfo list(VehicleQuery query) {
        return getDataTable(vehicleService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VEHICLE_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(vehicleService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VEHICLE_ADD + "')")
    @Log(title = "访客车辆登记", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody VehicleRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(vehicleService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VEHICLE_ENTRY + "')")
    @Log(title = "访客车辆入场", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/entry")
    public AjaxResult entry(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestParam("version") Integer version,
                            @RequestParam(value = "entryAt", required = false) String entryAt) {
        vehicleService.entry(companyId, id, version, entryAt);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VEHICLE_EXIT + "')")
    @Log(title = "访客车辆离场", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/exit")
    public AjaxResult exit(@PathVariable("id") Long id,
                           @RequestParam("companyId") Long companyId,
                           @RequestParam("version") Integer version,
                           @RequestParam(value = "exitAt", required = false) String exitAt) {
        vehicleService.exit(companyId, id, version, exitAt);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VEHICLE_PARKING + "')")
    @Log(title = "访客车辆停车登记", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/parking")
    public AjaxResult parking(@PathVariable("id") Long id,
                              @RequestBody VehicleParkingRequest request) {
        vehicleService.parking(id, request);
        return AjaxResult.success();
    }
}
