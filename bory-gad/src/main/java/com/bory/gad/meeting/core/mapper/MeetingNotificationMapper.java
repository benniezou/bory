package com.bory.gad.meeting.core.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.meeting.core.domain.MeetingNotification;
import org.apache.ibatis.annotations.Mapper;

/**
 * GAD 会议通知记录 Mapper。
 */
@Mapper
public interface MeetingNotificationMapper extends BaseMapper<MeetingNotification> {
}
