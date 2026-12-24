package com.bory.gad.meeting.execution.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.meeting.execution.domain.MeetingException;
import org.apache.ibatis.annotations.Mapper;

/** GAD 会议现场异常 Mapper。 */
@Mapper
public interface MeetingExceptionMapper extends BaseMapper<MeetingException> {
}
