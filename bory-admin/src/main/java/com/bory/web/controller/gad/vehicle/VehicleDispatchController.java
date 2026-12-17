package com.bory.web.controller.gad.vehicle;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.vehicle.operation.constants.VehicleDispatchPermissions;
import com.bory.gad.vehicle.operation.dto.VehicleActionRequest;
import com.bory.gad.vehicle.operation.dto.VehicleDispatchQuery;
import com.bory.gad.vehicle.operation.dto.VehicleDispatchUpsertRequest;
import com.bory.gad.vehicle.operation.service.IVehicleDispatchService;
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
 * 车辆派车单接口（GAD-08 批次3B）。
 *
 * <p>状态流转：DRAFT → CONFIRMED（校验同车同驾驶员时间重叠、校验关联用车申请并联动标记 DISPATCHED）
 * → IN_PROGRESS → RETURNED → COMPLETED（联动用车申请 COMPLETED）；DRAFT/CONFIRMED → CANCELLED
 * （已确认取消时释放用车申请）。
 */
@RestController
@RequestMapping("/gad/vehicle/dispatch")
public class VehicleDispatchController extends BaseController {

    private final IVehicleDispatchService dispatchService;

    public VehicleDispatchController(IVehicleDispatchService dispatchService) {
        this.dispatchService = dispatchService;
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleDispatchPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(VehicleDispatchQuery query) {
        return getDataTable(dispatchService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleDispatchPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(dispatchService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleDispatchPermissions.ADD + "')")
    @Log(title = "车辆派车单新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody VehicleDispatchUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(dispatchService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleDispatchPermissions.EDIT + "')")
    @Log(title = "车辆派车单修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody VehicleDispatchUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        dispatchService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleDispatchPermissions.CONFIRM + "')")
    @Log(title = "车辆派车单确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        dispatchService.confirm(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleDispatchPermissions.START + "')")
    @Log(title = "车辆派车单开始执行", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/start")
    public AjaxResult start(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestHeader(value = "Idempotency-Key", required = false)
                            String idempotencyKey) {
        dispatchService.start(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleDispatchPermissions.RETURN + "')")
    @Log(title = "车辆派车单登记归还", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/return")
    public AjaxResult markReturned(@PathVariable("id") Long id,
                                   @RequestParam("companyId") Long companyId,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        dispatchService.markReturned(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleDispatchPermissions.COMPLETE + "')")
    @Log(title = "车辆派车单完成", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/complete")
    public AjaxResult complete(@PathVariable("id") Long id,
                               @RequestParam("companyId") Long companyId,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        dispatchService.complete(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleDispatchPermissions.CANCEL + "')")
    @Log(title = "车辆派车单取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestBody(required = false) VehicleActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        dispatchService.cancel(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
