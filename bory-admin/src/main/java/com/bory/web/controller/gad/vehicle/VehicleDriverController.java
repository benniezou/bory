package com.bory.web.controller.gad.vehicle;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.vehicle.archive.constants.VehicleDriverPermissions;
import com.bory.gad.vehicle.archive.dto.VehicleDriverQuery;
import com.bory.gad.vehicle.archive.dto.VehicleDriverStatusRequest;
import com.bory.gad.vehicle.archive.dto.VehicleDriverUpsertRequest;
import com.bory.gad.vehicle.archive.service.IVehicleDriverService;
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
 * 车辆驾驶员及操作人员档案接口（GAD-08）。
 *
 * <p>状态流转：ACTIVE ⇄ SUSPENDED，ACTIVE/SUSPENDED → INACTIVE（终态）。
 */
@RestController
@RequestMapping("/gad/vehicle/driver")
public class VehicleDriverController extends BaseController {

    private final IVehicleDriverService driverService;

    public VehicleDriverController(IVehicleDriverService driverService) {
        this.driverService = driverService;
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleDriverPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(VehicleDriverQuery query) {
        return getDataTable(driverService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleDriverPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(driverService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleDriverPermissions.ADD + "')")
    @Log(title = "驾驶员档案新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody VehicleDriverUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(driverService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleDriverPermissions.EDIT + "')")
    @Log(title = "驾驶员档案修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody VehicleDriverUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        driverService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleDriverPermissions.STATUS + "')")
    @Log(title = "驾驶员状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable("id") Long id,
                                   @RequestParam("companyId") Long companyId,
                                   @RequestParam(value = "targetStatus", required = false) String targetStatus,
                                   @RequestParam(value = "reason", required = false) String reason,
                                   @RequestBody(required = false) VehicleDriverStatusRequest request,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        String target = targetStatus;
        String actionReason = reason;
        if (request != null) {
            String fromBody = firstNonBlank(request.getTargetStatus(), request.getStatus());
            if (fromBody != null) {
                target = fromBody;
            }
            String bodyReason = firstNonBlank(request.getReason(), request.getComment());
            if (bodyReason != null) {
                actionReason = bodyReason;
            }
        }
        driverService.changeStatus(companyId, id, target, actionReason, idempotencyKey);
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
