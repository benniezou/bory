package com.bory.web.controller.gad.visitor;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.visitor.constants.VisitorPermissions;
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
 * GAD-05.3 来访申请接口（含临时来访 WALK_IN）。
 *
 * <p>申请与预约共用来访单表：创建时 sourceType 留空由服务端解析（缺省 APPLICATION，
 * 显式 WALK_IN 则记临时来访）；被访人确认走 confirm 端点。
 */
@RestController
@RequestMapping("/gad/visitor/application")
public class VisitorApplicationController extends BaseController {

    private final VisitorAppointmentService appointmentService;

    public VisitorApplicationController(VisitorAppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.APPLICATION_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(VisitorAppointmentQuery query) {
        return getDataTable(appointmentService.pageApplications(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.APPLICATION_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(appointmentService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.APPLICATION_ADD + "')")
    @Log(title = "访客来访申请新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody VisitorAppointmentUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(appointmentService.create(request, null, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.APPLICATION_EDIT + "')")
    @Log(title = "访客来访申请修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody VisitorAppointmentUpsertRequest request) {
        request.setId(id);
        appointmentService.update(id, request);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.APPLICATION_EDIT + "')")
    @Log(title = "访客来访申请变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/change")
    public AjaxResult change(@PathVariable("id") Long id,
                             @RequestBody VisitorAppointmentUpsertRequest request) {
        request.setId(id);
        appointmentService.change(id, request);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.APPLICATION_SUBMIT + "')")
    @Log(title = "访客来访申请提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("version") Integer version) {
        appointmentService.submit(companyId, id, version);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.APPLICATION_CANCEL + "')")
    @Log(title = "访客来访申请取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("version") Integer version,
                             @RequestParam("reason") String reason) {
        appointmentService.cancel(companyId, id, version, reason);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.APPLICATION_CONFIRM + "')")
    @Log(title = "访客来访申请确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestParam("version") Integer version,
                              @RequestParam("decision") String decision,
                              @RequestParam(value = "comment", required = false) String comment) {
        appointmentService.confirm(companyId, id, version, decision, comment);
        return AjaxResult.success();
    }
}
