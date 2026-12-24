package com.bory.gad.meeting.execution.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.meeting.execution.domain.MeetingServiceExecution;
import org.apache.ibatis.annotations.Mapper;

/** GAD 会议服务执行记录 Mapper。 */
@Mapper
public interface MeetingServiceExecutionMapper extends BaseMapper<MeetingServiceExecution> {
}
