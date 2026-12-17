package com.bory.gad.meeting.minutes.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.meeting.minutes.domain.MeetingMinutes;
import org.apache.ibatis.annotations.Mapper;

/** GAD 会议纪要 Mapper。 */
@Mapper
public interface MeetingMinutesMapper extends BaseMapper<MeetingMinutes> {
}
