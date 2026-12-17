package com.bory.web.controller.gad.vehicle;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.vehicle.operation.constants.VehicleMeterPermissions;
import com.bory.gad.vehicle.operation.dto.VehicleMeterCreateRequest;
import com.bory.gad.vehicle.operation.dto.VehicleMeterQuery;
import com.bory.gad.vehicle.operation.service.IVehicleMeterService;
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
 * 车辆计量记录接口（GAD-08 批次3B）。
 *
 * <p>登记周期/维修/导入/修正类计量台账；非修正记录里程与运行小时须单调不减，
 * 修正记录须填写原因且复核人与登记人不得相同。
 */
@RestController
@RequestMapping("/gad/vehicle/meter")
public class VehicleMeterController extends BaseController {

    private final IVehicleMeterService meterService;

    public VehicleMeterController(IVehicleMeterService meterService) {
        this.meterService = meterService;
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleMeterPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(VehicleMeterQuery query) {
        return getDataTable(meterService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleMeterPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(meterService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleMeterPermissions.ADD + "')")
    @Log(title = "车辆计量记录新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody VehicleMeterCreateRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(meterService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleMeterPermissions.CONFIRM + "')")
    @Log(title = "车辆计量记录复核", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        meterService.confirm(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }
}
