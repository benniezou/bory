package com.bory.gad.meeting.execution.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.meeting.execution.domain.MeetingServiceRequestLine;
import org.apache.ibatis.annotations.Mapper;

/** GAD 会议服务申请明细 Mapper。 */
@Mapper
public interface MeetingServiceRequestLineMapper extends BaseMapper<MeetingServiceRequestLine> {
}
