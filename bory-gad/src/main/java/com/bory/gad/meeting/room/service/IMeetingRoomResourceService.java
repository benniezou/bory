package com.bory.gad.meeting.room.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.meeting.room.dto.MeetingRoomConfigStatusRequest;
import com.bory.gad.meeting.room.dto.MeetingRoomResourceQuery;
import com.bory.gad.meeting.room.dto.MeetingRoomResourceUpsertRequest;
import com.bory.gad.meeting.room.vo.MeetingRoomResourceVO;

/** 会议室办公资源配置服务。 */
public interface IMeetingRoomResourceService {

    IPage<MeetingRoomResourceVO> page(MeetingRoomResourceQuery query);

    MeetingRoomResourceVO detail(Long companyId, Long id);

    String create(MeetingRoomResourceUpsertRequest request, String idempotencyKey);

    void update(MeetingRoomResourceUpsertRequest request, String idempotencyKey);

    void changeStatus(Long companyId, Long id, MeetingRoomConfigStatusRequest request, String idempotencyKey);
}
