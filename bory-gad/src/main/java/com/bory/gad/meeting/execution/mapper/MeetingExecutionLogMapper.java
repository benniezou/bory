package com.bory.gad.meeting.execution.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.meeting.execution.domain.MeetingExecutionLog;
import org.apache.ibatis.annotations.Mapper;

/** GAD 会议执行日志 Mapper。 */
@Mapper
public interface MeetingExecutionLogMapper extends BaseMapper<MeetingExecutionLog> {
}
