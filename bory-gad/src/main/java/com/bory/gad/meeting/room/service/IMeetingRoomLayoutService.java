package com.bory.gad.meeting.room.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.meeting.room.dto.MeetingRoomConfigStatusRequest;
import com.bory.gad.meeting.room.dto.MeetingRoomLayoutQuery;
import com.bory.gad.meeting.room.dto.MeetingRoomLayoutUpsertRequest;
import com.bory.gad.meeting.room.vo.MeetingRoomLayoutVO;

/** 会议室座位布局服务（无归属列，按所属会议室校验）。 */
public interface IMeetingRoomLayoutService {

    IPage<MeetingRoomLayoutVO> page(MeetingRoomLayoutQuery query);

    MeetingRoomLayoutVO detail( Long id);

    String create(MeetingRoomLayoutUpsertRequest request, String idempotencyKey);

    void update(MeetingRoomLayoutUpsertRequest request, String idempotencyKey);

    void changeStatus( Long id, MeetingRoomConfigStatusRequest request, String idempotencyKey);
}
