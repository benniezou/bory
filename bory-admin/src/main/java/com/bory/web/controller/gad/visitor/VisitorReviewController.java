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
import com.bory.gad.visitor.service.VisitorAppointmentService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * GAD-05.4 来访审核与确认接口。
 *
 * <p>审核动作按通过 / 驳回 / 退回拆成独立端点，不提供通用 decision 入口；
 * 驳回与退回必须填写意见（服务端校验）。
 */
@RestController
@RequestMapping("/gad/visitor/review")
public class VisitorReviewController extends BaseController {

    private final VisitorAppointmentService appointmentService;

    public VisitorReviewController(VisitorAppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.REVIEW_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(VisitorAppointmentQuery query) {
        return getDataTable(appointmentService.pageReviews(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.REVIEW_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(appointmentService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.REVIEW_CONFIRM + "')")
    @Log(title = "访客来访审核通过", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestParam("version") Integer version,
                              @RequestParam(value = "comment", required = false) String comment) {
        appointmentService.confirm(companyId, id, version,
                VisitorAppointment.RESULT_APPROVED, comment);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.REVIEW_REJECT + "')")
    @Log(title = "访客来访审核驳回", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reject")
    public AjaxResult reject(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestParam("version") Integer version,
                             @RequestParam("comment") String comment) {
        appointmentService.confirm(companyId, id, version,
                VisitorAppointment.RESULT_REJECTED, comment);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.REVIEW_RETURN + "')")
    @Log(title = "访客来访审核退回", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/return")
    public AjaxResult returned(@PathVariable("id") Long id,
                               @RequestParam("companyId") Long companyId,
                               @RequestParam("version") Integer version,
                               @RequestParam("comment") String comment) {
        appointmentService.confirm(companyId, id, version,
                VisitorAppointment.RESULT_RETURNED, comment);
        return AjaxResult.success();
    }
}
