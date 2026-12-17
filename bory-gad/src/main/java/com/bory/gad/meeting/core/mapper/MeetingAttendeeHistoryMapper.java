package com.bory.gad.meeting.core.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.meeting.core.domain.MeetingAttendeeHistory;
import org.apache.ibatis.annotations.Mapper;

/**
 * GAD 会议参会人员变更历史 Mapper。
 */
@Mapper
public interface MeetingAttendeeHistoryMapper extends BaseMapper<MeetingAttendeeHistory> {
}
