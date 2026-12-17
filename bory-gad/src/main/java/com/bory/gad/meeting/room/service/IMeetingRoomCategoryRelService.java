package com.bory.gad.meeting.room.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.meeting.room.dto.MeetingRoomCategoryRelQuery;
import com.bory.gad.meeting.room.dto.MeetingRoomCategoryRelRequest;
import com.bory.gad.meeting.room.vo.MeetingRoomCategoryRelVO;

/** 会议室分类关联服务（无 company_id 列，按所属会议室 company_id 隔离）。 */
public interface IMeetingRoomCategoryRelService {

    IPage<MeetingRoomCategoryRelVO> page(MeetingRoomCategoryRelQuery query);

    String bind(MeetingRoomCategoryRelRequest request, String idempotencyKey);

    void unbind(Long companyId, Long roomId, Long categoryId, String idempotencyKey);
}
