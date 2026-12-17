package com.bory.gad.meeting.minutes.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.meeting.minutes.domain.MeetingMinutesVersion;
import org.apache.ibatis.annotations.Mapper;

/** GAD 会议纪要版本历史 Mapper（只追加，不提供更新/删除调用）。 */
@Mapper
public interface MeetingMinutesVersionMapper extends BaseMapper<MeetingMinutesVersion> {
}
