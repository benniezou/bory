package com.bory.gad.meeting.minutes.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.meeting.minutes.domain.MeetingExpenseLine;
import org.apache.ibatis.annotations.Mapper;

/** GAD 会议费用明细 Mapper。 */
@Mapper
public interface MeetingExpenseLineMapper extends BaseMapper<MeetingExpenseLine> {
}
