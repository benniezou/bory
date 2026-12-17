package com.bory.gad.meeting.room.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.meeting.room.dto.MeetingRoomQuery;
import com.bory.gad.meeting.room.dto.MeetingRoomStatusChangeRequest;
import com.bory.gad.meeting.room.dto.MeetingRoomUpsertRequest;
import com.bory.gad.meeting.room.vo.MeetingRoomStatusHistoryVO;
import com.bory.gad.meeting.room.vo.MeetingRoomVO;
import com.bory.gad.meeting.room.vo.MeetingRoomVersionVO;

import java.util.List;

/** 会议室档案服务（GAD-04 批次5A）。 */
public interface IMeetingRoomService {

    IPage<MeetingRoomVO> page(MeetingRoomQuery query);

    MeetingRoomVO detail(Long companyId, Long id);

    String create(MeetingRoomUpsertRequest request, String idempotencyKey);

    void update(MeetingRoomUpsertRequest request, String idempotencyKey);

    void changeStatus(Long companyId, Long id, MeetingRoomStatusChangeRequest request, String idempotencyKey);

    List<MeetingRoomVersionVO> versions(Long companyId, Long id);

    List<MeetingRoomStatusHistoryVO> statusHistory(Long companyId, Long id);
}
