package com.bory.web.controller.gad.meeting;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.meeting.room.constants.MeetingRoomCalendarPermissions;
import com.bory.gad.meeting.room.dto.MeetingRoomCalendarQuery;
import com.bory.gad.meeting.room.dto.MeetingRoomCalendarUpsertRequest;
import com.bory.gad.meeting.room.service.IMeetingRoomCalendarService;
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
 * 会议室特殊开放日历接口（GAD-04 批次5A）。
 *
 * <p>company_id 落表隔离；calendar_type 取 OPEN/CLOSED：OPEN 必须成对填写时间且 start &lt; end，
 * CLOSED 禁止填写时间；同会议室同日期同开始时间唯一（CLOSED 的 start_time 为 NULL 由服务层判重）。
 */
@RestController
@RequestMapping("/gad/meeting/room-calendar")
public class MeetingRoomCalendarController extends BaseController {

    private final IMeetingRoomCalendarService calendarService;

    public MeetingRoomCalendarController(IMeetingRoomCalendarService calendarService) {
        this.calendarService = calendarService;
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomCalendarPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(MeetingRoomCalendarQuery query) {
        return getDataTable(calendarService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomCalendarPermissions.ADD + "')")
    @Log(title = "会议室特殊日历新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody MeetingRoomCalendarUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(calendarService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomCalendarPermissions.EDIT + "')")
    @Log(title = "会议室特殊日历修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody MeetingRoomCalendarUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        calendarService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingRoomCalendarPermissions.DELETE + "')")
    @Log(title = "会议室特殊日历删除", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{id}")
    public AjaxResult delete(@PathVariable("id") Long id,
                             @RequestParam(value = "companyId", required = false) Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        calendarService.delete(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }
}
