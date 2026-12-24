package com.bory.gad.meeting.minutes.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.meeting.minutes.domain.MeetingResolutionTracking;
import org.apache.ibatis.annotations.Mapper;

/** GAD 会议决议跟踪记录 Mapper。 */
@Mapper
public interface MeetingResolutionTrackingMapper extends BaseMapper<MeetingResolutionTracking> {
}
