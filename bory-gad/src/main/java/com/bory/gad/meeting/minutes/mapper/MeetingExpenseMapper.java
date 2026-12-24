package com.bory.gad.meeting.minutes.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.meeting.minutes.domain.MeetingExpense;
import org.apache.ibatis.annotations.Mapper;

/** GAD 会议费用登记 Mapper。 */
@Mapper
public interface MeetingExpenseMapper extends BaseMapper<MeetingExpense> {
}
