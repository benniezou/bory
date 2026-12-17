package com.bory.web.controller.gad.meeting;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.meeting.core.constants.MeetingAttendeePermissions;
import com.bory.gad.meeting.core.dto.MeetingAttendeeActionRequest;
import com.bory.gad.meeting.core.dto.MeetingAttendeeAttendanceRequest;
import com.bory.gad.meeting.core.dto.MeetingAttendeeQuery;
import com.bory.gad.meeting.core.dto.MeetingAttendeeRespondRequest;
import com.bory.gad.meeting.core.dto.MeetingAttendeeUpsertRequest;
import com.bory.gad.meeting.core.service.IMeetingAttendeeService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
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
 * 会议参会人员接口（GAD-04 批次5C：gad_meeting_attendee）。
 *
 * <p>INTERNAL 必填 employee_id、EXTERNAL 可选 visitor_id；姓名/部门/联系方式/邮箱为建档快照，
 * 类型与人员关联创建后不可变更；同会议同员工/同访客重复拒绝；
 * 新增/移除/角色变更/邀请与出勤状态变更均同事务追加 gad_meeting_attendee_history 变更历史。
 */
@RestController
@RequestMapping("/gad/meeting/attendee")
public class MeetingAttendeeController extends BaseController {

    private final IMeetingAttendeeService attendeeService;

    public MeetingAttendeeController(IMeetingAttendeeService attendeeService) {
        this.attendeeService = attendeeService;
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingAttendeePermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(MeetingAttendeeQuery query) {
        return getDataTable(attendeeService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingAttendeePermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId) {
        return AjaxResult.success(attendeeService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingAttendeePermissions.ADD + "')")
    @Log(title = "参会人员新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody MeetingAttendeeUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(attendeeService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingAttendeePermissions.EDIT + "')")
    @Log(title = "参会人员修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody MeetingAttendeeUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        attendeeService.update(id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingAttendeePermissions.REMOVE + "')")
    @Log(title = "参会人员移除", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestParam(value = "reason", required = false) String reason,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        attendeeService.remove(companyId, id, reason, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingAttendeePermissions.INVITE + "')")
    @Log(title = "参会人员邀请", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/invite")
    public AjaxResult invite(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestBody(required = false) MeetingAttendeeActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        attendeeService.invite(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingAttendeePermissions.RESPOND + "')")
    @Log(title = "参会人员邀请响应", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/respond")
    public AjaxResult respond(@PathVariable("id") Long id,
                              @RequestParam(value = "companyId", required = false) Long companyId,
                              @RequestBody(required = false) MeetingAttendeeRespondRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        attendeeService.respond(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingAttendeePermissions.ATTENDANCE + "')")
    @Log(title = "参会人员出勤登记", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/attendance")
    public AjaxResult markAttendance(@PathVariable("id") Long id,
                                     @RequestParam(value = "companyId", required = false) Long companyId,
                                     @RequestBody(required = false) MeetingAttendeeAttendanceRequest request,
                                     @RequestHeader(value = "Idempotency-Key", required = false)
                                     String idempotencyKey) {
        attendeeService.markAttendance(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }
}
