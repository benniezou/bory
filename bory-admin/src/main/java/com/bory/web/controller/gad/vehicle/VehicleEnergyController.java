package com.bory.web.controller.gad.vehicle;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.vehicle.operation.constants.VehicleEnergyPermissions;
import com.bory.gad.vehicle.operation.dto.VehicleEnergyQuery;
import com.bory.gad.vehicle.operation.dto.VehicleEnergyUpsertRequest;
import com.bory.gad.vehicle.operation.service.IVehicleEnergyService;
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
 * 车辆能源补给记录接口（GAD-08 批次3B）。
 *
 * <p>状态流转：DRAFT → CONFIRMED → REVERSED；新建默认 CONFIRMED，仅草稿可修改/确认，已冲销不可再改。
 */
@RestController
@RequestMapping("/gad/vehicle/energy")
public class VehicleEnergyController extends BaseController {

    private final IVehicleEnergyService energyService;

    public VehicleEnergyController(IVehicleEnergyService energyService) {
        this.energyService = energyService;
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleEnergyPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(VehicleEnergyQuery query) {
        return getDataTable(energyService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleEnergyPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(energyService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleEnergyPermissions.ADD + "')")
    @Log(title = "车辆能源记录新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody VehicleEnergyUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(energyService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleEnergyPermissions.EDIT + "')")
    @Log(title = "车辆能源记录修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody VehicleEnergyUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        energyService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleEnergyPermissions.CONFIRM + "')")
    @Log(title = "车辆能源记录确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        energyService.confirm(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleEnergyPermissions.REVERSE + "')")
    @Log(title = "车辆能源记录冲销", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reverse")
    public AjaxResult reverse(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        energyService.reverse(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }
}
