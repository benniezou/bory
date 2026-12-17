package com.bory.web.controller.gad.vehicle;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.vehicle.cost.constants.VehicleExpensePermissions;
import com.bory.gad.vehicle.cost.dto.VehicleExpenseActionRequest;
import com.bory.gad.vehicle.cost.dto.VehicleExpenseQuery;
import com.bory.gad.vehicle.cost.dto.VehicleExpenseSyncLogQuery;
import com.bory.gad.vehicle.cost.dto.VehicleExpenseSyncResultRequest;
import com.bory.gad.vehicle.cost.dto.VehicleExpenseUpsertRequest;
import com.bory.gad.vehicle.cost.service.IVehicleExpenseService;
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
 * 车辆费用登记及 GAD-10 费用归集交接接口（GAD-08 批次3C）。
 *
 * <p>状态流转：DRAFT → CONFIRMED（生成 PENDING 归集交接记录）→ 回执登记 SUCCESS/FAILED；
 * DRAFT → CANCELLED；CONFIRMED 且归集 PENDING/FAILED → CANCELLED（同步冲回交接记录）。
 */
@RestController
@RequestMapping("/gad/vehicle/expense")
public class VehicleExpenseController extends BaseController {

    private final IVehicleExpenseService expenseService;

    public VehicleExpenseController(IVehicleExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleExpensePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(VehicleExpenseQuery query) {
        return getDataTable(expenseService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleExpensePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(expenseService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleExpensePermissions.ADD + "')")
    @Log(title = "车辆费用新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody VehicleExpenseUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(expenseService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleExpensePermissions.EDIT + "')")
    @Log(title = "车辆费用修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody VehicleExpenseUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        expenseService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleExpensePermissions.CONFIRM + "')")
    @Log(title = "车辆费用确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        expenseService.confirm(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleExpensePermissions.CANCEL + "')")
    @Log(title = "车辆费用取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestBody(required = false) VehicleExpenseActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        expenseService.cancel(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleExpensePermissions.SYNC + "')")
    @GetMapping("/sync-logs")
    public TableDataInfo syncLogs(VehicleExpenseSyncLogQuery query) {
        return getDataTable(expenseService.syncLogsPage(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VehicleExpensePermissions.SYNC + "')")
    @Log(title = "车辆费用归集结果登记", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/sync-logs/{logId}/result")
    public AjaxResult markSyncResult(@PathVariable("logId") Long logId,
                                     @RequestParam("companyId") Long companyId,
                                     @RequestBody VehicleExpenseSyncResultRequest request,
                                     @RequestHeader(value = "Idempotency-Key", required = false)
                                     String idempotencyKey) {
        expenseService.markSyncResult(companyId, logId, request, idempotencyKey);
        return AjaxResult.success();
    }
}
