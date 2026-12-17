package com.bory.gad.meeting.minutes.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.meeting.minutes.domain.MeetingResolution;
import org.apache.ibatis.annotations.Mapper;

/** GAD 会议决议事项 Mapper。 */
@Mapper
public interface MeetingResolutionMapper extends BaseMapper<MeetingResolution> {
}
