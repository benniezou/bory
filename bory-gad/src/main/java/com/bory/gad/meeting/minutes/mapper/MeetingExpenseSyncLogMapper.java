package com.bory.gad.meeting.minutes.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.meeting.minutes.domain.MeetingExpenseSyncLog;
import org.apache.ibatis.annotations.Mapper;

/** GAD 会议费用归集交接记录 Mapper。 */
@Mapper
public interface MeetingExpenseSyncLogMapper extends BaseMapper<MeetingExpenseSyncLog> {
}
