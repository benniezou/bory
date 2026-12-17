package com.bory.gad.meeting.core.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.meeting.core.domain.MeetingAttendee;
import org.apache.ibatis.annotations.Mapper;

/**
 * GAD 会议参会人员 Mapper。
 */
@Mapper
public interface MeetingAttendeeMapper extends BaseMapper<MeetingAttendee> {
}
