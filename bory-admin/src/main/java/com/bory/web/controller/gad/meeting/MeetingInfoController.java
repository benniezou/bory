package com.bory.web.controller.gad.meeting;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.meeting.core.constants.MeetingInfoPermissions;
import com.bory.gad.meeting.core.dto.MeetingInfoActionRequest;
import com.bory.gad.meeting.core.dto.MeetingInfoQuery;
import com.bory.gad.meeting.core.dto.MeetingInfoUpsertRequest;
import com.bory.gad.meeting.core.service.IMeetingInfoService;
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
 * 正式会议主档接口（GAD-04 批次5C：会议基础信息 gad_meeting）。
 *
 * <p>会议编号由编号规则 GAD_MEETING（GAD-MTxxxxxx）自动发放，拒绝手工指定；
 * 状态机：PLANNED →(ready) READY；PLANNED/READY →(postpone，必填原因) POSTPONED；
 * POSTPONED →(reschedule，填写新计划时间) PLANNED；PLANNED/READY/POSTPONED →(cancel，必填原因) CANCELLED；
 * 仅 PLANNED/READY/POSTPONED 可编辑主档，每次更新/流转递增 data_version 并以 CAS 乐观锁防并发。
 */
@RestController
@RequestMapping("/gad/meeting/info")
public class MeetingInfoController extends BaseController {

    private final IMeetingInfoService meetingInfoService;

    public MeetingInfoController(IMeetingInfoService meetingInfoService) {
        this.meetingInfoService = meetingInfoService;
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingInfoPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(MeetingInfoQuery query) {
        return getDataTable(meetingInfoService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingInfoPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(meetingInfoService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingInfoPermissions.ADD + "')")
    @Log(title = "正式会议新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody MeetingInfoUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(meetingInfoService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingInfoPermissions.EDIT + "')")
    @Log(title = "正式会议修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody MeetingInfoUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        meetingInfoService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingInfoPermissions.READY + "')")
    @Log(title = "正式会议就绪", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/ready")
    public AjaxResult markReady(@PathVariable("id") Long id,
                                @RequestParam(value = "companyId", required = false) Long companyId,
                                @RequestBody(required = false) MeetingInfoActionRequest request,
                                @RequestHeader(value = "Idempotency-Key", required = false)
                                String idempotencyKey) {
        meetingInfoService.markReady(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingInfoPermissions.POSTPONE + "')")
    @Log(title = "正式会议延期", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/postpone")
    public AjaxResult postpone(@PathVariable("id") Long id,
                               @RequestParam(value = "companyId", required = false) Long companyId,
                               @RequestBody(required = false) MeetingInfoActionRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        meetingInfoService.postpone(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingInfoPermissions.RESCHEDULE + "')")
    @Log(title = "正式会议改期", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reschedule")
    public AjaxResult reschedule(@PathVariable("id") Long id,
                                 @RequestParam(value = "companyId", required = false) Long companyId,
                                 @RequestBody(required = false) MeetingInfoActionRequest request,
                                 @RequestHeader(value = "Idempotency-Key", required = false)
                                 String idempotencyKey) {
        meetingInfoService.reschedule(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingInfoPermissions.CANCEL + "')")
    @Log(title = "正式会议取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) MeetingInfoActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        meetingInfoService.cancel(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
