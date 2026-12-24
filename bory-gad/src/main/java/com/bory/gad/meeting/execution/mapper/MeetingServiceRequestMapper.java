package com.bory.gad.meeting.execution.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.meeting.execution.domain.MeetingServiceRequest;
import org.apache.ibatis.annotations.Mapper;

/** GAD 会议服务申请 Mapper。 */
@Mapper
public interface MeetingServiceRequestMapper extends BaseMapper<MeetingServiceRequest> {
}
