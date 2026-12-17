package com.bory.gad.meeting.room.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.meeting.room.dto.MeetingRoomCategoryQuery;
import com.bory.gad.meeting.room.dto.MeetingRoomCategoryUpsertRequest;
import com.bory.gad.meeting.room.dto.MeetingRoomConfigStatusRequest;
import com.bory.gad.meeting.room.vo.MeetingRoomCategoryVO;

import java.util.List;

/** 会议室分类服务：支持集团级（company_id 为空）与公司级树形分类。 */
public interface IMeetingRoomCategoryService {

    IPage<MeetingRoomCategoryVO> page(MeetingRoomCategoryQuery query);

    List<MeetingRoomCategoryVO> tree(Long companyId, String status);

    MeetingRoomCategoryVO detail(Long companyId, Long id);

    String create(MeetingRoomCategoryUpsertRequest request, String idempotencyKey);

    void update(MeetingRoomCategoryUpsertRequest request, String idempotencyKey);

    void changeStatus(Long companyId, Long id, MeetingRoomConfigStatusRequest request, String idempotencyKey);
}
