package com.bory.web.controller.gad.vehicle;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.vehicle.safety.constants.VehicleExceptionPermissions;
import com.bory.gad.vehicle.safety.dto.VehicleExceptionActionRequest;
import com.bory.gad.vehicle.safety.dto.VehicleExceptionProcessRequest;
import com.bory.gad.vehicle.safety.dto.VehicleExceptionQuery;
import com.bory.gad.vehicle.safety.dto.VehicleExceptionResolveRequest;
import com.bory.gad.vehicle.safety.dto.VehicleExceptionUpsertRequest;
import com.bory.gad.vehicle.safety.service.IVehicleExceptionService;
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
 * 车辆异常及故障登记接口（GAD-08 批次3C）。
 *
 * <p>状态流转：OPEN → PROCESSING → RESOLVED → CLOSED；开始处理可指定责任人（缺省当前操作人），
 * 解决前必须填写处理结果，CLOSED 终态不可修改。
 */
@RestController
@RequestMapping("/gad/vehicle/exception")
public class VehicleExceptionController extends BaseController {

    private final IVehicleExceptionService exceptionService;

    public VehicleExceptionController(IVehicleExceptionService exceptionService) {
        this.exceptionService = exceptionService;
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleExceptionPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(VehicleExceptionQuery query) {
        return getDataTable(exceptionService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleExceptionPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(exceptionService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleExceptionPermissions.ADD + "')")
    @Log(title = "车辆异常记录新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody VehicleExceptionUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(exceptionService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleExceptionPermissions.EDIT + "')")
    @Log(title = "车辆异常记录修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody VehicleExceptionUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        exceptionService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleExceptionPermissions.PROCESS + "')")
    @Log(title = "车辆异常处理", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/process")
    public AjaxResult process(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestBody(required = false) VehicleExceptionProcessRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        exceptionService.process(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleExceptionPermissions.RESOLVE + "')")
    @Log(title = "车辆异常解决", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/resolve")
    public AjaxResult resolve(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestBody(required = false) VehicleExceptionResolveRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        exceptionService.resolve(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleExceptionPermissions.CLOSE + "')")
    @Log(title = "车辆异常关闭", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/close")
    public AjaxResult close(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestBody(required = false) VehicleExceptionActionRequest request,
                            @RequestHeader(value = "Idempotency-Key", required = false)
                            String idempotencyKey) {
        exceptionService.close(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
