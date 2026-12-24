package com.bory.web.controller.gad.visitor;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.visitor.constants.VisitorPermissions;
import com.bory.gad.visitor.dto.BelongingCheckRequest;
import com.bory.gad.visitor.dto.BelongingRequest;
import com.bory.gad.visitor.dto.VehicleParkingRequest;
import com.bory.gad.visitor.dto.VehicleRequest;
import com.bory.gad.visitor.dto.VisitorAppointmentQuery;
import com.bory.gad.visitor.dto.VisitorAppointmentUpsertRequest;
import com.bory.gad.visitor.dto.VisitorVisitCheckinRequest;
import com.bory.gad.visitor.dto.VisitorVisitCheckoutRequest;
import com.bory.gad.visitor.dto.VisitorVisitDecisionRequest;
import com.bory.gad.visitor.dto.VisitorVisitPassExtendRequest;
import com.bory.gad.visitor.dto.VisitorVisitPassIssueRequest;
import com.bory.gad.visitor.dto.VisitorVisitReasonRequest;
import com.bory.gad.visitor.service.VisitorVisitService;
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
 * 统一来访管理接口：预约/申请/审核/入访/在厂/异常/离访/通行证，物品与车辆子表。
 */
@RestController
@RequestMapping("/gad/visitor/visit")
public class VisitorVisitController extends BaseController {

    private final VisitorVisitService visitService;

    public VisitorVisitController(VisitorVisitService visitService) {
        this.visitService = visitService;
    }

    // ------------------------------------------------------------ 主表

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VISIT_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(VisitorAppointmentQuery query) {
        return getDataTable(visitService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VISIT_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id) {
        return AjaxResult.success(visitService.detail(id));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VISIT_ADD + "')")
    @Log(title = "来访管理新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody VisitorAppointmentUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(visitService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VISIT_EDIT + "')")
    @Log(title = "来访管理修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody VisitorAppointmentUpsertRequest request) {
        request.setId(id);
        visitService.update(id, request);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VISIT_SUBMIT + "')")
    @Log(title = "来访管理提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                             @RequestParam("version") Integer version) {
        visitService.submit(id, version);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VISIT_CANCEL + "')")
    @Log(title = "来访管理取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam("version") Integer version,
                             @RequestParam("reason") String reason) {
        visitService.cancel(id, version, reason);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VISIT_CHANGE + "')")
    @Log(title = "来访管理变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/change")
    public AjaxResult change(@PathVariable("id") Long id,
                             @RequestBody VisitorAppointmentUpsertRequest request) {
        request.setId(id);
        visitService.change(id, request);
        return AjaxResult.success();
    }

    // ------------------------------------------------------------ 审核

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VISIT_CONFIRM + "')")
    @Log(title = "来访管理确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestBody VisitorVisitDecisionRequest request) {
        visitService.confirm(id, request);
        return AjaxResult.success();
    }

    // ------------------------------------------------------------ 入访 / 在厂 / 异常 / 离访

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VISIT_CHECKIN + "')")
    @Log(title = "入访登记", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/checkin")
    public AjaxResult checkin(@PathVariable("id") Long id,
                              @RequestBody VisitorVisitCheckinRequest request) {
        visitService.checkin(id, request);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VISIT_CHECKIN + "')")
    @Log(title = "进入在厂", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/enter")
    public AjaxResult enter(@PathVariable("id") Long id,
                            @RequestParam("version") Integer version) {
        visitService.enter(id, version);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VISIT_CHECKIN + "')")
    @Log(title = "拒绝入厂", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reject")
    public AjaxResult reject(@PathVariable("id") Long id,
                             @RequestBody VisitorVisitReasonRequest request) {
        visitService.reject(id, request);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VISIT_CHECKIN + "')")
    @Log(title = "来访异常登记", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/abnormal")
    public AjaxResult abnormal(@PathVariable("id") Long id,
                               @RequestBody VisitorVisitReasonRequest request) {
        visitService.abnormal(id, request);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VISIT_CHECKOUT + "')")
    @Log(title = "离访登记", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/checkout")
    public AjaxResult checkout(@PathVariable("id") Long id,
                               @RequestBody VisitorVisitCheckoutRequest request) {
        visitService.checkout(id, request);
        return AjaxResult.success();
    }

    // ------------------------------------------------------------ 通行证

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VISIT_PASS + "')")
    @Log(title = "通行证发放", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/{id}/pass/issue")
    public AjaxResult passIssue(@PathVariable("id") Long id,
                                @RequestBody VisitorVisitPassIssueRequest request) {
        visitService.passIssue(id, request);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VISIT_PASS + "')")
    @Log(title = "通行证归还", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/pass/return")
    public AjaxResult passReturn(@PathVariable("id") Long id,
                                 @RequestParam("version") Integer version) {
        visitService.passReturn(id, version);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VISIT_PASS + "')")
    @Log(title = "通行证撤销", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/pass/revoke")
    public AjaxResult passRevoke(@PathVariable("id") Long id,
                                 @RequestBody VisitorVisitReasonRequest request) {
        visitService.passRevoke(id, request);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VISIT_PASS + "')")
    @Log(title = "通行证挂失", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/pass/lost")
    public AjaxResult passLost(@PathVariable("id") Long id,
                               @RequestBody VisitorVisitReasonRequest request) {
        visitService.passLost(id, request);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VISIT_PASS + "')")
    @Log(title = "通行证延期", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/pass/extend")
    public AjaxResult passExtend(@PathVariable("id") Long id,
                                 @RequestBody VisitorVisitPassExtendRequest request) {
        visitService.passExtend(id, request);
        return AjaxResult.success();
    }

    // ------------------------------------------------------------ 物品子表

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VISIT_QUERY + "')")
    @GetMapping("/{id}/belongings")
    public AjaxResult listBelongings(@PathVariable("id") Long id) {
        return AjaxResult.success(visitService.listBelongings(id));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VISIT_BELONGING + "')")
    @Log(title = "来访物品登记", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/{id}/belongings")
    public AjaxResult createBelonging(@PathVariable("id") Long id,
                                      @RequestBody BelongingRequest request,
                                      @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(visitService.createBelonging(id, request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VISIT_BELONGING + "')")
    @Log(title = "来访物品放行确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/belongings/{belongingId}/approve")
    public AjaxResult approveBelonging(@PathVariable("id") Long id,
                                       @PathVariable("belongingId") Long belongingId,
                                       @RequestParam("version") Integer version,
                                       @RequestParam("result") String result,
                                       @RequestParam(value = "remark", required = false) String remark) {
        visitService.approveBelonging(id, belongingId, version, result, remark);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VISIT_BELONGING + "')")
    @Log(title = "来访物品出入核对", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/belongings/{belongingId}/check")
    public AjaxResult checkBelonging(@PathVariable("id") Long id,
                                     @PathVariable("belongingId") Long belongingId,
                                     @RequestBody BelongingCheckRequest request) {
        visitService.checkBelonging(id, belongingId, request);
        return AjaxResult.success();
    }

    // ------------------------------------------------------------ 车辆子表

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VISIT_QUERY + "')")
    @GetMapping("/{id}/vehicles")
    public AjaxResult listVehicles(@PathVariable("id") Long id) {
        return AjaxResult.success(visitService.listVehicles(id));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VISIT_VEHICLE + "')")
    @Log(title = "来访车辆登记", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/{id}/vehicles")
    public AjaxResult createVehicle(@PathVariable("id") Long id,
                                    @RequestBody VehicleRequest request,
                                    @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(visitService.createVehicle(id, request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VISIT_VEHICLE + "')")
    @Log(title = "来访车辆入场", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/vehicles/{vehicleId}/entry")
    public AjaxResult vehicleEntry(@PathVariable("id") Long id,
                                   @PathVariable("vehicleId") Long vehicleId,
                                   @RequestParam("version") Integer version,
                                   @RequestParam(value = "entryAt", required = false) String entryAt) {
        visitService.vehicleEntry(id, vehicleId, version, entryAt);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VISIT_VEHICLE + "')")
    @Log(title = "来访车辆离场", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/vehicles/{vehicleId}/exit")
    public AjaxResult vehicleExit(@PathVariable("id") Long id,
                                  @PathVariable("vehicleId") Long vehicleId,
                                  @RequestParam("version") Integer version,
                                  @RequestParam(value = "exitAt", required = false) String exitAt) {
        visitService.vehicleExit(id, vehicleId, version, exitAt);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VISIT_VEHICLE + "')")
    @Log(title = "来访车辆停车登记", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/vehicles/{vehicleId}/parking")
    public AjaxResult vehicleParking(@PathVariable("id") Long id,
                                     @PathVariable("vehicleId") Long vehicleId,
                                     @RequestBody VehicleParkingRequest request) {
        visitService.vehicleParking(id, vehicleId, request);
        return AjaxResult.success();
    }
}
