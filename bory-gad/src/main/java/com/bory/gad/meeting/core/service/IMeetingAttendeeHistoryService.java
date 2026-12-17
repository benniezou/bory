package com.bory.gad.meeting.core.service;

import com.bory.gad.meeting.core.dto.MeetingAttendeeHistoryQuery;
import com.bory.gad.meeting.core.vo.MeetingAttendeeHistoryVO;

import java.util.List;

/** GAD-04 批次5C 参会人员变更历史查询服务（gad_meeting_attendee_history，只读）。 */
public interface IMeetingAttendeeHistoryService {

    List<MeetingAttendeeHistoryVO> list(MeetingAttendeeHistoryQuery query);
}
