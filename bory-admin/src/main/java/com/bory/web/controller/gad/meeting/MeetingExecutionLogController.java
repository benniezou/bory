package com.bory.web.controller.gad.meeting;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.meeting.execution.constants.MeetingExecutionLogPermissions;
import com.bory.gad.meeting.execution.dto.MeetingExecutionActionRequest;
import com.bory.gad.meeting.execution.dto.MeetingExecutionLogQuery;
import com.bory.gad.meeting.execution.service.IMeetingExecutionLogService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 会议执行日志与正式会议执行动作接口（GAD-04 批次5D：gad_meeting_execution_log，联动 5C gad_meeting）。
 *
 * <p>动作白名单与来源状态：START(READY/PLANNED)、PAUSE(IN_PROGRESS)、RESUME(PAUSED)、
 * END(IN_PROGRESS/PAUSED)、POSTPONE(PLANNED/READY，必填原因)、
 * CANCEL(PLANNED/READY/POSTPONED/IN_PROGRESS/PAUSED，必填原因)、
 * EXTEND(PLANNED/READY/IN_PROGRESS/PAUSED，延长分钟数 > 0)；终态 COMPLETED/CANCELLED 禁止以上动作；
 * EXCEPTION 与通用 record 仅登记日志不改会议状态（终态亦允许）；
 * 正式会议状态推进以 data_version CAS 乐观锁防并发。
 */
@RestController
@RequestMapping("/gad/meeting/execution-log")
public class MeetingExecutionLogController extends BaseController {

    private final IMeetingExecutionLogService meetingExecutionLogService;

    public MeetingExecutionLogController(IMeetingExecutionLogService meetingExecutionLogService) {
        this.meetingExecutionLogService = meetingExecutionLogService;
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExecutionLogPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(MeetingExecutionLogQuery query) {
        return getDataTable(meetingExecutionLogService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExecutionLogPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(meetingExecutionLogService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExecutionLogPermissions.START + "')")
    @Log(title = "会议执行开始", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{meetingId}/start")
    public AjaxResult start(@PathVariable("meetingId") Long meetingId,
                            @RequestParam(value = "companyId", required = false) Long companyId,
                            @RequestBody(required = false) MeetingExecutionActionRequest request,
                            @RequestHeader(value = "Idempotency-Key", required = false)
                            String idempotencyKey) {
        return AjaxResult.success(meetingExecutionLogService.start(companyId, meetingId, request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExecutionLogPermissions.PAUSE + "')")
    @Log(title = "会议执行暂停", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{meetingId}/pause")
    public AjaxResult pause(@PathVariable("meetingId") Long meetingId,
                            @RequestParam(value = "companyId", required = false) Long companyId,
                            @RequestBody(required = false) MeetingExecutionActionRequest request,
                            @RequestHeader(value = "Idempotency-Key", required = false)
                            String idempotencyKey) {
        return AjaxResult.success(meetingExecutionLogService.pause(companyId, meetingId, request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExecutionLogPermissions.RESUME + "')")
    @Log(title = "会议执行恢复", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{meetingId}/resume")
    public AjaxResult resume(@PathVariable("meetingId") Long meetingId,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) MeetingExecutionActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(meetingExecutionLogService.resume(companyId, meetingId, request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExecutionLogPermissions.END + "')")
    @Log(title = "会议执行结束", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{meetingId}/end")
    public AjaxResult end(@PathVariable("meetingId") Long meetingId,
                          @RequestParam(value = "companyId", required = false) Long companyId,
                          @RequestBody(required = false) MeetingExecutionActionRequest request,
                          @RequestHeader(value = "Idempotency-Key", required = false)
                          String idempotencyKey) {
        return AjaxResult.success(meetingExecutionLogService.end(companyId, meetingId, request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExecutionLogPermissions.POSTPONE + "')")
    @Log(title = "会议执行延期", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{meetingId}/postpone")
    public AjaxResult postpone(@PathVariable("meetingId") Long meetingId,
                               @RequestParam(value = "companyId", required = false) Long companyId,
                               @RequestBody(required = false) MeetingExecutionActionRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        return AjaxResult.success(meetingExecutionLogService.postpone(companyId, meetingId, request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExecutionLogPermissions.CANCEL + "')")
    @Log(title = "会议执行取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{meetingId}/cancel")
    public AjaxResult cancel(@PathVariable("meetingId") Long meetingId,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) MeetingExecutionActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(meetingExecutionLogService.cancel(companyId, meetingId, request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExecutionLogPermissions.EXTEND + "')")
    @Log(title = "会议执行延长", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{meetingId}/extend")
    public AjaxResult extend(@PathVariable("meetingId") Long meetingId,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) MeetingExecutionActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(meetingExecutionLogService.extend(companyId, meetingId, request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExecutionLogPermissions.EXCEPTION + "')")
    @Log(title = "会议执行异常登记", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{meetingId}/exception")
    public AjaxResult recordException(@PathVariable("meetingId") Long meetingId,
                                      @RequestParam(value = "companyId", required = false) Long companyId,
                                      @RequestBody(required = false) MeetingExecutionActionRequest request,
                                      @RequestHeader(value = "Idempotency-Key", required = false)
                                      String idempotencyKey) {
        return AjaxResult.success(meetingExecutionLogService.recordException(
                companyId, meetingId, request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExecutionLogPermissions.RECORD + "')")
    @Log(title = "会议执行日志登记", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{meetingId}/record")
    public AjaxResult record(@PathVariable("meetingId") Long meetingId,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) MeetingExecutionActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(meetingExecutionLogService.record(companyId, meetingId, request, idempotencyKey));
    }
}
