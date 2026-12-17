package com.bory.web.controller.gad.meeting;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.meeting.booking.constants.MeetingApplicationPermissions;
import com.bory.gad.meeting.booking.dto.MeetingApplicationActionRequest;
import com.bory.gad.meeting.booking.dto.MeetingApplicationQuery;
import com.bory.gad.meeting.booking.dto.MeetingApplicationReviewRequest;
import com.bory.gad.meeting.booking.dto.MeetingApplicationUpsertRequest;
import com.bory.gad.meeting.booking.service.IMeetingApplicationService;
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
 * 会议申请接口（GAD-04 批次5B：会议申请 + 申请会议室需求）。
 *
 * <p>申请单号由编号规则 GAD_MEETING_APPLICATION（GAD-MAxxxxxx）发放且拒绝手工指定；
 * DRAFT/RETURNED 可编辑（会议室需求整单替换）并可再次提交；审核人不得为发起人；
 * 所有写接口要求 Idempotency-Key。
 */
@RestController
@RequestMapping("/gad/meeting/application")
public class MeetingApplicationController extends BaseController {

    private final IMeetingApplicationService applicationService;

    public MeetingApplicationController(IMeetingApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingApplicationPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(MeetingApplicationQuery query) {
        return getDataTable(applicationService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingApplicationPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(applicationService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingApplicationPermissions.ADD + "')")
    @Log(title = "会议申请新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody MeetingApplicationUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(applicationService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingApplicationPermissions.EDIT + "')")
    @Log(title = "会议申请修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody MeetingApplicationUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        applicationService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingApplicationPermissions.SUBMIT + "')")
    @Log(title = "会议申请提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        applicationService.submit(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingApplicationPermissions.REVIEW + "')")
    @Log(title = "会议申请审核", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/review")
    public AjaxResult review(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody MeetingApplicationReviewRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        applicationService.review(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingApplicationPermissions.ARRANGE + "')")
    @Log(title = "会议申请安排", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/arrange")
    public AjaxResult arrange(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestBody(required = false) MeetingApplicationActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        applicationService.arrange(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingApplicationPermissions.CANCEL + "')")
    @Log(title = "会议申请取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) MeetingApplicationActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        applicationService.cancel(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
