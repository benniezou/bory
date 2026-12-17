package com.bory.gad.meeting.room.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.meeting.room.dto.MeetingRoomCalendarQuery;
import com.bory.gad.meeting.room.dto.MeetingRoomCalendarUpsertRequest;
import com.bory.gad.meeting.room.vo.MeetingRoomCalendarVO;

/** 会议室特殊开放日历服务。 */
public interface IMeetingRoomCalendarService {

    IPage<MeetingRoomCalendarVO> page(MeetingRoomCalendarQuery query);

    String create(MeetingRoomCalendarUpsertRequest request, String idempotencyKey);

    void update(MeetingRoomCalendarUpsertRequest request, String idempotencyKey);

    void delete(Long companyId, Long id, String idempotencyKey);
}
