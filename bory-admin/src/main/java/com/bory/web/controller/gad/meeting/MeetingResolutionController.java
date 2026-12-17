package com.bory.web.controller.gad.meeting;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.meeting.minutes.constants.MeetingResolutionPermissions;
import com.bory.gad.meeting.minutes.dto.MeetingResolutionActionRequest;
import com.bory.gad.meeting.minutes.dto.MeetingResolutionCompleteRequest;
import com.bory.gad.meeting.minutes.dto.MeetingResolutionQuery;
import com.bory.gad.meeting.minutes.dto.MeetingResolutionTrackRequest;
import com.bory.gad.meeting.minutes.dto.MeetingResolutionUpsertRequest;
import com.bory.gad.meeting.minutes.service.IMeetingResolutionService;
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
 * 会议决议事项接口（GAD-04 批次5E：gad_meeting_resolution + gad_meeting_resolution_tracking）。
 *
 * <p>决议编号由编号规则 GAD_MEETING_RESOLUTION（GAD-MRSxxxxxx）自动发放，拒绝手工指定；
 * 任务跟踪语义：新建 OPEN（进度 0）→ 进度跟踪（同事务追加跟踪记录，0&lt;p&lt;100 进入 IN_PROGRESS）→
 * 完成确认（必填完成说明，写 completion_note/progress=100/completed_at/confirmed_by/confirmed_at，
 * 完成确认人不得为建立人或责任人）→ COMPLETED；OPEN/IN_PROGRESS →(due_date 已过) OVERDUE；
 * OPEN/IN_PROGRESS/OVERDUE →(必填原因) CANCELLED。
 */
@RestController
@RequestMapping("/gad/meeting/resolution")
public class MeetingResolutionController extends BaseController {

    private final IMeetingResolutionService meetingResolutionService;

    public MeetingResolutionController(IMeetingResolutionService meetingResolutionService) {
        this.meetingResolutionService = meetingResolutionService;
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingResolutionPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(MeetingResolutionQuery query) {
        return getDataTable(meetingResolutionService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingResolutionPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(meetingResolutionService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingResolutionPermissions.TRACKING + "')")
    @GetMapping("/{id}/tracking")
    public AjaxResult tracking(@PathVariable("id") Long id,
                               @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(meetingResolutionService.tracking(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingResolutionPermissions.ADD + "')")
    @Log(title = "会议决议新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody MeetingResolutionUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(meetingResolutionService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingResolutionPermissions.EDIT + "')")
    @Log(title = "会议决议修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody MeetingResolutionUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        meetingResolutionService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingResolutionPermissions.TRACK + "')")
    @Log(title = "会议决议进度跟踪", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/track")
    public AjaxResult track(@PathVariable("id") Long id,
                            @RequestParam(value = "companyId", required = false) Long companyId,
                            @RequestBody(required = false) MeetingResolutionTrackRequest request,
                            @RequestHeader(value = "Idempotency-Key", required = false)
                            String idempotencyKey) {
        meetingResolutionService.track(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingResolutionPermissions.COMPLETE + "')")
    @Log(title = "会议决议完成确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/complete")
    public AjaxResult complete(@PathVariable("id") Long id,
                               @RequestParam(value = "companyId", required = false) Long companyId,
                               @RequestBody(required = false) MeetingResolutionCompleteRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        meetingResolutionService.complete(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingResolutionPermissions.OVERDUE + "')")
    @Log(title = "会议决议标记逾期", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/overdue")
    public AjaxResult overdue(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestBody(required = false) MeetingResolutionActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        meetingResolutionService.markOverdue(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingResolutionPermissions.CANCEL + "')")
    @Log(title = "会议决议取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) MeetingResolutionActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        meetingResolutionService.cancel(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
