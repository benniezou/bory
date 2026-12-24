package com.bory.web.controller.gad.meeting;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.gad.meeting.booking.constants.MeetingReviewPermissions;
import com.bory.gad.meeting.booking.dto.MeetingReviewHistoryQuery;
import com.bory.gad.meeting.booking.service.IMeetingReviewHistoryService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 会议人工审核历史只读查询接口（GAD-04 批次5B：gad_meeting_review_history）。
 */
@RestController
@RequestMapping("/gad/meeting/review-history")
public class MeetingReviewHistoryController extends BaseController {

    private final IMeetingReviewHistoryService reviewHistoryService;

    public MeetingReviewHistoryController(IMeetingReviewHistoryService reviewHistoryService) {
        this.reviewHistoryService = reviewHistoryService;
    }

    @PreAuthorize("@ss.hasPermi('" + MeetingReviewPermissions.LIST + "')")
    @GetMapping("/list")
    public AjaxResult list(MeetingReviewHistoryQuery query) {
        return AjaxResult.success(reviewHistoryService.list(query));
    }
}
