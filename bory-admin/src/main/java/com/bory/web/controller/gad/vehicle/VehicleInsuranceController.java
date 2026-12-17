package com.bory.web.controller.gad.vehicle;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.vehicle.archive.constants.VehicleInsurancePermissions;
import com.bory.gad.vehicle.archive.dto.VehicleInsuranceActionRequest;
import com.bory.gad.vehicle.archive.dto.VehicleInsuranceQuery;
import com.bory.gad.vehicle.archive.dto.VehicleInsuranceUpsertRequest;
import com.bory.gad.vehicle.archive.service.IVehicleInsuranceService;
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
 * 车辆保险记录接口（GAD-08）。
 *
 * <p>状态流转：ACTIVE → CANCELLED（终态）；仅 ACTIVE 可修改与取消。
 */
@RestController
@RequestMapping("/gad/vehicle/insurance")
public class VehicleInsuranceController extends BaseController {

    private final IVehicleInsuranceService insuranceService;

    public VehicleInsuranceController(IVehicleInsuranceService insuranceService) {
        this.insuranceService = insuranceService;
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleInsurancePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(VehicleInsuranceQuery query) {
        return getDataTable(insuranceService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleInsurancePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(insuranceService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleInsurancePermissions.ADD + "')")
    @Log(title = "车辆保险新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody VehicleInsuranceUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(insuranceService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleInsurancePermissions.EDIT + "')")
    @Log(title = "车辆保险修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody VehicleInsuranceUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        insuranceService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleInsurancePermissions.CANCEL + "')")
    @Log(title = "车辆保险取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestBody(required = false) VehicleInsuranceActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        String reason = null;
        if (request != null) {
            reason = firstNonBlank(request.getReason(), request.getComment(), request.getRemark());
        }
        insuranceService.cancel(companyId, id, reason, idempotencyKey);
        return AjaxResult.success();
    }

    private static String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (value != null && !value.trim().isEmpty()) {
                return value;
            }
        }
        return null;
    }
}
