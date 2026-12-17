package com.bory.web.controller.gad.vehicle;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.vehicle.archive.constants.VehicleCheckPermissions;
import com.bory.gad.vehicle.archive.dto.VehicleCheckCreateRequest;
import com.bory.gad.vehicle.archive.dto.VehicleCheckQuery;
import com.bory.gad.vehicle.archive.service.IVehicleCheckService;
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
 * 车辆日常安全检查记录接口（GAD-08）。
 *
 * <p>检查编号按 GAD_VEHICLE_CHECK 规则生成；记录仅创建与一次复核确认。
 */
@RestController
@RequestMapping("/gad/vehicle/check")
public class VehicleCheckController extends BaseController {

    private final IVehicleCheckService checkService;

    public VehicleCheckController(IVehicleCheckService checkService) {
        this.checkService = checkService;
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleCheckPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(VehicleCheckQuery query) {
        return getDataTable(checkService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleCheckPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(checkService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleCheckPermissions.ADD + "')")
    @Log(title = "车辆日常检查新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody VehicleCheckCreateRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(checkService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleCheckPermissions.CONFIRM + "')")
    @Log(title = "车辆日常检查复核", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        checkService.confirm(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }
}
