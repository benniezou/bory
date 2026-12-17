package com.bory.gad.meeting.core.service;

import com.bory.gad.meeting.core.dto.MeetingRoomRelQuery;
import com.bory.gad.meeting.core.dto.MeetingRoomRelUpsertRequest;
import com.bory.gad.meeting.core.vo.MeetingRoomRelVO;

import java.util.List;

/** GAD-04 批次5C 会议会议室关联服务（gad_meeting_room_rel）。 */
public interface IMeetingRoomRelService {

    List<MeetingRoomRelVO> list(MeetingRoomRelQuery query);

    MeetingRoomRelVO detail(Long companyId, Long id);

    String create(MeetingRoomRelUpsertRequest request, String rawKey);

    void update(Long id, MeetingRoomRelUpsertRequest request, String rawKey);

    void remove(Long companyId, Long id, String rawKey);
}
