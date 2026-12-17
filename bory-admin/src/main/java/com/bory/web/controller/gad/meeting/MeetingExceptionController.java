package com.bory.web.controller.gad.meeting;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.meeting.execution.constants.MeetingExceptionPermissions;
import com.bory.gad.meeting.execution.dto.MeetingExceptionActionRequest;
import com.bory.gad.meeting.execution.dto.MeetingExceptionQuery;
import com.bory.gad.meeting.execution.dto.MeetingExceptionUpsertRequest;
import com.bory.gad.meeting.execution.service.IMeetingExceptionService;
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
 * 会议现场异常接口（GAD-04 批次5D：gad_meeting_exception）。
 *
 * <p>异常编号由编号规则 GAD_MEETING_EXCEPTION（GAD-MEXXXXXXX）自动发放，拒绝手工指定；
 * 状态机：OPEN →(assign) PROCESSING →(resolve，必填处理结果) RESOLVED →(verify，复核关闭) CLOSED；
 * 仅 OPEN/PROCESSING 可编辑与指派；复核人不得为解决人。
 */
@RestController
@RequestMapping("/gad/meeting/exception")
public class MeetingExceptionController extends BaseController {

    private final IMeetingExceptionService meetingExceptionService;

    public MeetingExceptionController(IMeetingExceptionService meetingExceptionService) {
        this.meetingExceptionService = meetingExceptionService;
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExceptionPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(MeetingExceptionQuery query) {
        return getDataTable(meetingExceptionService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExceptionPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(meetingExceptionService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExceptionPermissions.ADD + "')")
    @Log(title = "会议现场异常新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody MeetingExceptionUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(meetingExceptionService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExceptionPermissions.EDIT + "')")
    @Log(title = "会议现场异常修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody MeetingExceptionUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        meetingExceptionService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExceptionPermissions.ASSIGN + "')")
    @Log(title = "会议现场异常指派", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/assign")
    public AjaxResult assign(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) MeetingExceptionActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        meetingExceptionService.assign(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExceptionPermissions.RESOLVE + "')")
    @Log(title = "会议现场异常解决", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/resolve")
    public AjaxResult resolve(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestBody(required = false) MeetingExceptionActionRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        meetingExceptionService.resolve(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingExceptionPermissions.VERIFY + "')")
    @Log(title = "会议现场异常复核关闭", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/verify")
    public AjaxResult verify(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) MeetingExceptionActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        meetingExceptionService.verify(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
