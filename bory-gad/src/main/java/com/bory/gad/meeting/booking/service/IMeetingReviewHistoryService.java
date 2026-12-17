package com.bory.gad.meeting.booking.service;

import com.bory.gad.meeting.booking.dto.MeetingReviewHistoryQuery;
import com.bory.gad.meeting.booking.vo.MeetingReviewHistoryVO;

import java.util.List;

/** GAD-04 会议人工审核历史查询服务（只读）。 */
public interface IMeetingReviewHistoryService {

    List<MeetingReviewHistoryVO> list(MeetingReviewHistoryQuery query);
}
