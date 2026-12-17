package com.bory.web.controller.gad.vehicle;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.vehicle.safety.constants.VehicleAccidentPermissions;
import com.bory.gad.vehicle.safety.dto.VehicleAccidentActionRequest;
import com.bory.gad.vehicle.safety.dto.VehicleAccidentQuery;
import com.bory.gad.vehicle.safety.dto.VehicleAccidentResolveRequest;
import com.bory.gad.vehicle.safety.dto.VehicleAccidentUpsertRequest;
import com.bory.gad.vehicle.safety.service.IVehicleAccidentService;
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
 * 车辆事故记录接口（GAD-08 批次3C）。
 *
 * <p>状态流转：REPORTED → INVESTIGATING → PROCESSING → RESOLVED → CLOSED；
 * 解决前必须已有调查结论，CLOSED 终态不可修改。
 */
@RestController
@RequestMapping("/gad/vehicle/accident")
public class VehicleAccidentController extends BaseController {

    private final IVehicleAccidentService accidentService;

    public VehicleAccidentController(IVehicleAccidentService accidentService) {
        this.accidentService = accidentService;
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleAccidentPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(VehicleAccidentQuery query) {
        return getDataTable(accidentService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleAccidentPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(accidentService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleAccidentPermissions.ADD + "')")
    @Log(title = "车辆事故记录新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody VehicleAccidentUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(accidentService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleAccidentPermissions.EDIT + "')")
    @Log(title = "车辆事故记录修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody VehicleAccidentUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        accidentService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleAccidentPermissions.INVESTIGATE + "')")
    @Log(title = "车辆事故调查", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/investigate")
    public AjaxResult investigate(@PathVariable("id") Long id,
                                  @RequestParam("companyId") Long companyId,
                                  @RequestBody(required = false) VehicleAccidentActionRequest request,
                                  @RequestHeader(value = "Idempotency-Key", required = false)
                                  String idempotencyKey) {
        accidentService.investigate(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleAccidentPermissions.PROCESS + "')")
    @Log(title = "车辆事故处理", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/process")
    public AjaxResult process(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestBody(required = false) VehicleAccidentActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        accidentService.process(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleAccidentPermissions.RESOLVE + "')")
    @Log(title = "车辆事故解决", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/resolve")
    public AjaxResult resolve(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestBody(required = false) VehicleAccidentResolveRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        accidentService.resolve(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleAccidentPermissions.CLOSE + "')")
    @Log(title = "车辆事故结案", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/close")
    public AjaxResult close(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestBody(required = false) VehicleAccidentActionRequest request,
                            @RequestHeader(value = "Idempotency-Key", required = false)
                            String idempotencyKey) {
        accidentService.close(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
