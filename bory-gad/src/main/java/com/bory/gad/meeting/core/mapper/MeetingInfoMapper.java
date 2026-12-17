package com.bory.gad.meeting.core.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.meeting.core.domain.MeetingInfo;
import org.apache.ibatis.annotations.Mapper;

/**
 * GAD 正式会议主档 Mapper。
 */
@Mapper
public interface MeetingInfoMapper extends BaseMapper<MeetingInfo> {
}
