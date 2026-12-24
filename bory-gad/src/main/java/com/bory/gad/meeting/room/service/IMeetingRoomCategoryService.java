package com.bory.gad.meeting.room.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.meeting.room.dto.MeetingRoomCategoryQuery;
import com.bory.gad.meeting.room.dto.MeetingRoomCategoryUpsertRequest;
import com.bory.gad.meeting.room.dto.MeetingRoomConfigStatusRequest;
import com.bory.gad.meeting.room.vo.MeetingRoomCategoryVO;

import java.util.List;

/** 会议室分类服务：支持树形分类管理，归属范围统一为 GROUP。 */
public interface IMeetingRoomCategoryService {

    IPage<MeetingRoomCategoryVO> page(MeetingRoomCategoryQuery query);

    List<MeetingRoomCategoryVO> tree( String status);

    MeetingRoomCategoryVO detail( Long id);

    String create(MeetingRoomCategoryUpsertRequest request, String idempotencyKey);

    void update(MeetingRoomCategoryUpsertRequest request, String idempotencyKey);

    void changeStatus( Long id, MeetingRoomConfigStatusRequest request, String idempotencyKey);
}
