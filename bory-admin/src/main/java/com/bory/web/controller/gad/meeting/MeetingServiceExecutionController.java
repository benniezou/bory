package com.bory.web.controller.gad.meeting;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.meeting.execution.constants.MeetingServiceExecutionPermissions;
import com.bory.gad.meeting.execution.dto.MeetingServiceExecutionAcceptRequest;
import com.bory.gad.meeting.execution.dto.MeetingServiceExecutionCompleteRequest;
import com.bory.gad.meeting.execution.dto.MeetingServiceExecutionCreateRequest;
import com.bory.gad.meeting.execution.dto.MeetingServiceExecutionQuery;
import com.bory.gad.meeting.execution.service.IMeetingServiceExecutionService;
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
 * 会议服务执行记录接口（GAD-04 批次5D：gad_meeting_service_execution）。
 *
 * <p>执行记录编号由编号规则 GAD_MEETING_SERVICE_EXECUTION（GAD-MSEXXXXXX）自动发放，拒绝手工指定；
 * 仅 CONFIRMED/PROCESSING 的申请可创建执行记录（申请联动为 PROCESSING 并补齐 assigned_to）；
 * 完成执行记录联动申请 PROCESSING → COMPLETED；验收仅 PENDING 且已完成，验收人不得为执行人，
 * 验收驳回时申请 COMPLETED → PROCESSING 重开。
 */
@RestController
@RequestMapping("/gad/meeting/service-execution")
public class MeetingServiceExecutionController extends BaseController {

    private final IMeetingServiceExecutionService meetingServiceExecutionService;

    public MeetingServiceExecutionController(IMeetingServiceExecutionService meetingServiceExecutionService) {
        this.meetingServiceExecutionService = meetingServiceExecutionService;
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingServiceExecutionPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(MeetingServiceExecutionQuery query) {
        return getDataTable(meetingServiceExecutionService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingServiceExecutionPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(meetingServiceExecutionService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingServiceExecutionPermissions.ADD + "')")
    @Log(title = "会议服务执行记录新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody MeetingServiceExecutionCreateRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(meetingServiceExecutionService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingServiceExecutionPermissions.COMPLETE + "')")
    @Log(title = "会议服务执行记录完成", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/complete")
    public AjaxResult complete(@PathVariable("id") Long id,
                               @RequestParam(value = "companyId", required = false) Long companyId,
                               @RequestBody MeetingServiceExecutionCompleteRequest request,
                               @RequestHeader(value = "Idempotency-Key", required = false)
                               String idempotencyKey) {
        meetingServiceExecutionService.complete(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingServiceExecutionPermissions.ACCEPT + "')")
    @Log(title = "会议服务执行记录验收", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/accept")
    public AjaxResult accept(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody MeetingServiceExecutionAcceptRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        meetingServiceExecutionService.accept(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
