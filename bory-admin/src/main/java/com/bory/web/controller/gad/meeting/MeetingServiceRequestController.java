package com.bory.web.controller.gad.meeting;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.meeting.execution.constants.MeetingServiceRequestPermissions;
import com.bory.gad.meeting.execution.dto.MeetingServiceRequestActionRequest;
import com.bory.gad.meeting.execution.dto.MeetingServiceRequestQuery;
import com.bory.gad.meeting.execution.dto.MeetingServiceRequestUpsertRequest;
import com.bory.gad.meeting.execution.service.IMeetingServiceRequestService;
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
 * 会议服务申请接口（GAD-04 批次5D：gad_meeting_service_request + gad_meeting_service_request_line）。
 *
 * <p>服务申请单号由编号规则 GAD_MEETING_SERVICE（GAD-MSxxxxxx）自动发放，拒绝手工指定；
 * 状态机：DRAFT →(submit) SUBMITTED；SUBMITTED →(confirm) CONFIRMED / →(reject，必填原因) REJECTED；
 * CONFIRMED/REJECTED →(assign/process) PROCESSING；PROCESSING →(complete，必填执行结果) COMPLETED；
 * DRAFT/SUBMITTED/CONFIRMED/PROCESSING →(cancel，必填原因) CANCELLED；仅 DRAFT 可编辑且明细整单替换；
 * 确认人不得为申请人。
 */
@RestController
@RequestMapping("/gad/meeting/service-request")
public class MeetingServiceRequestController extends BaseController {

    private final IMeetingServiceRequestService meetingServiceRequestService;

    public MeetingServiceRequestController(IMeetingServiceRequestService meetingServiceRequestService) {
        this.meetingServiceRequestService = meetingServiceRequestService;
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingServiceRequestPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(MeetingServiceRequestQuery query) {
        return getDataTable(meetingServiceRequestService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingServiceRequestPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(meetingServiceRequestService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingServiceRequestPermissions.ADD + "')")
    @Log(title = "会议服务申请新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody MeetingServiceRequestUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(meetingServiceRequestService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingServiceRequestPermissions.EDIT + "')")
    @Log(title = "会议服务申请修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody MeetingServiceRequestUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        meetingServiceRequestService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingServiceRequestPermissions.SUBMIT + "')")
    @Log(title = "会议服务申请提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        meetingServiceRequestService.submit(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingServiceRequestPermissions.CONFIRM + "')")
    @Log(title = "会议服务申请确认", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/confirm")
    public AjaxResult confirm(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestBody(required = false) MeetingServiceRequestActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        meetingServiceRequestService.confirm(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingServiceRequestPermissions.REJECT + "')")
    @Log(title = "会议服务申请驳回", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/reject")
    public AjaxResult reject(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) MeetingServiceRequestActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        meetingServiceRequestService.reject(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingServiceRequestPermissions.ASSIGN + "')")
    @Log(title = "会议服务申请指派", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/assign")
    public AjaxResult assign(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) MeetingServiceRequestActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        meetingServiceRequestService.assign(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingServiceRequestPermissions.PROCESS + "')")
    @Log(title = "会议服务申请开始处理", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/process")
    public AjaxResult process(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestBody(required = false) MeetingServiceRequestActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        meetingServiceRequestService.process(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingServiceRequestPermissions.COMPLETE + "')")
    @Log(title = "会议服务申请完成", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/complete")
    public AjaxResult complete(@PathVariable("id") Long id,
                               @RequestParam(value = "companyId", required = false) Long companyId,
                               @RequestBody(required = false) MeetingServiceRequestActionRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        meetingServiceRequestService.complete(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingServiceRequestPermissions.CANCEL + "')")
    @Log(title = "会议服务申请取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) MeetingServiceRequestActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        meetingServiceRequestService.cancel(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
