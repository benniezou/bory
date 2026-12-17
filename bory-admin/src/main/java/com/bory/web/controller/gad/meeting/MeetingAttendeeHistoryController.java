package com.bory.web.controller.gad.meeting;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.gad.meeting.core.constants.MeetingAttendeeHistoryPermissions;
import com.bory.gad.meeting.core.dto.MeetingAttendeeHistoryQuery;
import com.bory.gad.meeting.core.service.IMeetingAttendeeHistoryService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 会议参会人员变更历史接口（GAD-04 批次5C：gad_meeting_attendee_history，只读）。
 *
 * <p>历史记录由参会人员新增/移除/角色变更/状态变更在同事务内追加，本接口仅提供按期查询。
 */
@RestController
@RequestMapping("/gad/meeting/attendee-history")
public class MeetingAttendeeHistoryController extends BaseController {

    private final IMeetingAttendeeHistoryService attendeeHistoryService;

    public MeetingAttendeeHistoryController(IMeetingAttendeeHistoryService attendeeHistoryService) {
        this.attendeeHistoryService = attendeeHistoryService;
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingAttendeeHistoryPermissions.LIST + "')")
    @GetMapping("/list")
    public AjaxResult list(MeetingAttendeeHistoryQuery query) {
        return AjaxResult.success(attendeeHistoryService.list(query));
    }
}
