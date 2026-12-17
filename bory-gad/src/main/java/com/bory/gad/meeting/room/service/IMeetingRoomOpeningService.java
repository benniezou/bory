package com.bory.gad.meeting.room.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.meeting.room.dto.MeetingRoomOpeningQuery;
import com.bory.gad.meeting.room.dto.MeetingRoomOpeningUpsertRequest;
import com.bory.gad.meeting.room.vo.MeetingRoomOpeningVO;

/** 会议室常规开放时段服务（无 company_id 列，按所属会议室 company_id 隔离）。 */
public interface IMeetingRoomOpeningService {

    IPage<MeetingRoomOpeningVO> page(MeetingRoomOpeningQuery query);

    String create(MeetingRoomOpeningUpsertRequest request, String idempotencyKey);

    void update(MeetingRoomOpeningUpsertRequest request, String idempotencyKey);

    void delete(Long companyId, Long id, String idempotencyKey);
}
