package com.bory.web.controller.gad.meeting;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.meeting.minutes.constants.MeetingMinutesPermissions;
import com.bory.gad.meeting.minutes.dto.MeetingMinutesActionRequest;
import com.bory.gad.meeting.minutes.dto.MeetingMinutesQuery;
import com.bory.gad.meeting.minutes.dto.MeetingMinutesUpsertRequest;
import com.bory.gad.meeting.minutes.service.IMeetingMinutesService;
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
 * 会议纪要接口（GAD-04 批次5E：gad_meeting_minutes + gad_meeting_minutes_version）。
 *
 * <p>纪要编号由编号规则 GAD_MEETING_MINUTES（GAD-MMxxxxxx）自动发放，拒绝手工指定；
 * 状态机：DRAFT →(confirm，确认人不得为记录人) CONFIRMED →(publish) PUBLISHED →(archive) ARCHIVED；
 * 版本历史只追加：新建写 v1 全量快照，每次修订版本号 +1 并追加新版本行（不覆盖历史），修订后回到 DRAFT。
 */
@RestController
@RequestMapping("/gad/meeting/minutes")
public class MeetingMinutesController extends BaseController {

    private final IMeetingMinutesService meetingMinutesService;

    public MeetingMinutesController(IMeetingMinutesService meetingMinutesService) {
        this.meetingMinutesService = meetingMinutesService;
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingMinutesPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(MeetingMinutesQuery query) {
        return getDataTable(meetingMinutesService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingMinutesPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(meetingMinutesService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingMinutesPermissions.VERSION + "')")
    @GetMapping("/{id}/versions")
    public AjaxResult versions(@PathVariable("id") Long id,
                               @RequestParam(value = "companyId", required = false) Long companyId,
                               @RequestParam(value = "versionNo", required = false) Integer versionNo) {
        return AjaxResult.success(meetingMinutesService.versions(companyId, id, versionNo));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingMinutesPermissions.ADD + "')")
    @Log(title = "会议纪要新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody MeetingMinutesUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(meetingMinutesService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingMinutesPermissions.EDIT + "')")
    @Log(title = "会议纪要修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody MeetingMinutesUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        meetingMinutesService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingMinutesPermissions.CONFIRM + "')")
    @Log(title = "会议纪要确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestBody(required = false) MeetingMinutesActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        meetingMinutesService.confirm(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingMinutesPermissions.PUBLISH + "')")
    @Log(title = "会议纪要发布", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/publish")
    public AjaxResult publish(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestBody(required = false) MeetingMinutesActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        meetingMinutesService.publish(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingMinutesPermissions.ARCHIVE + "')")
    @Log(title = "会议纪要归档", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/archive")
    public AjaxResult archive(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestBody(required = false) MeetingMinutesActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        meetingMinutesService.archive(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
