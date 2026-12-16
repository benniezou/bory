package com.bory.web.controller.gad.visitor;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.visitor.constants.VisitorPermissions;
import com.bory.gad.visitor.domain.VisitorAppointment;
import com.bory.gad.visitor.dto.VisitorAppointmentQuery;
import com.bory.gad.visitor.dto.VisitorAppointmentUpsertRequest;
import com.bory.gad.visitor.service.VisitorAppointmentService;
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
 * GAD-05.2 来访预约接口。
 *
 * <p>草稿保存、提交、变更、取消各走各的端点，没有通用改状态入口；
 * 创建要求 Idempotency-Key 请求头，companyId 一律必传且服务端只做范围收窄。
 */
@RestController
@RequestMapping("/gad/visitor/appointment")
public class VisitorAppointmentController extends BaseController {

    private final VisitorAppointmentService appointmentService;

    public VisitorAppointmentController(VisitorAppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.APPOINTMENT_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(VisitorAppointmentQuery query) {
        return getDataTable(appointmentService.pageAppointments(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.APPOINTMENT_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(appointmentService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.APPOINTMENT_ADD + "')")
    @Log(title = "访客来访预约新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody VisitorAppointmentUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(appointmentService.create(request,
                VisitorAppointment.SOURCE_APPOINTMENT, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.APPOINTMENT_EDIT + "')")
    @Log(title = "访客来访预约修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody VisitorAppointmentUpsertRequest request) {
        request.setId(id);
        appointmentService.update(id, request);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.APPOINTMENT_SUBMIT + "')")
    @Log(title = "访客来访预约提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("version") Integer version) {
        appointmentService.submit(companyId, id, version);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.APPOINTMENT_CANCEL + "')")
    @Log(title = "访客来访预约取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("version") Integer version,
                             @RequestParam("reason") String reason) {
        appointmentService.cancel(companyId, id, version, reason);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.APPOINTMENT_CHANGE + "')")
    @Log(title = "访客来访预约变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/change")
    public AjaxResult change(@PathVariable("id") Long id,
                             @RequestBody VisitorAppointmentUpsertRequest request) {
        request.setId(id);
        appointmentService.change(id, request);
        return AjaxResult.success();
    }
}
