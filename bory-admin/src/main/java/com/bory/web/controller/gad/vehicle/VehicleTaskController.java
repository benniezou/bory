package com.bory.web.controller.gad.vehicle;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.vehicle.operation.constants.VehicleTaskPermissions;
import com.bory.gad.vehicle.operation.dto.VehicleTaskAssignRequest;
import com.bory.gad.vehicle.operation.dto.VehicleTaskQuery;
import com.bory.gad.vehicle.operation.dto.VehicleTaskUpsertRequest;
import com.bory.gad.vehicle.operation.service.IVehicleTaskService;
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
 * 车辆任务接口（GAD-08 批次3B）。
 *
 * <p>状态流转：REGISTERED → ASSIGNED（指派车辆/驾驶员）→ IN_PROGRESS → COMPLETED；
 * REGISTERED/ASSIGNED → CANCELLED。仅 REGISTERED 可修改。
 */
@RestController
@RequestMapping("/gad/vehicle/task")
public class VehicleTaskController extends BaseController {

    private final IVehicleTaskService taskService;

    public VehicleTaskController(IVehicleTaskService taskService) {
        this.taskService = taskService;
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleTaskPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(VehicleTaskQuery query) {
        return getDataTable(taskService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleTaskPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(taskService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleTaskPermissions.ADD + "')")
    @Log(title = "车辆任务新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody VehicleTaskUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(taskService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleTaskPermissions.EDIT + "')")
    @Log(title = "车辆任务修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody VehicleTaskUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        taskService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleTaskPermissions.ASSIGN + "')")
    @Log(title = "车辆任务指派", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/assign")
    public AjaxResult assign(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestBody VehicleTaskAssignRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        taskService.assign(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleTaskPermissions.START + "')")
    @Log(title = "车辆任务开始", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/start")
    public AjaxResult start(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestHeader(value = "Idempotency-Key", required = false)
                            String idempotencyKey) {
        taskService.start(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleTaskPermissions.COMPLETE + "')")
    @Log(title = "车辆任务完成", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/complete")
    public AjaxResult complete(@PathVariable("id") Long id,
                               @RequestParam("companyId") Long companyId,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        taskService.complete(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleTaskPermissions.CANCEL + "')")
    @Log(title = "车辆任务取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        taskService.cancel(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }
}
