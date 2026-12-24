package com.bory.gad.meeting.minutes.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.meeting.minutes.dto.MeetingResolutionActionRequest;
import com.bory.gad.meeting.minutes.dto.MeetingResolutionCompleteRequest;
import com.bory.gad.meeting.minutes.dto.MeetingResolutionQuery;
import com.bory.gad.meeting.minutes.dto.MeetingResolutionTrackRequest;
import com.bory.gad.meeting.minutes.dto.MeetingResolutionUpsertRequest;
import com.bory.gad.meeting.minutes.vo.MeetingResolutionTrackingVO;
import com.bory.gad.meeting.minutes.vo.MeetingResolutionVO;

import java.util.List;

/** GAD-04 批次5E 会议决议事项服务（gad_meeting_resolution / gad_meeting_resolution_tracking）。 */
public interface IMeetingResolutionService {

    IPage<MeetingResolutionVO> page(MeetingResolutionQuery query);

    MeetingResolutionVO detail( Long id);

    /** 进度跟踪历史（按操作时间倒序）。 */
    List<MeetingResolutionTrackingVO> tracking( Long id);

    String create(MeetingResolutionUpsertRequest request, String rawKey);

    void update(Long id, MeetingResolutionUpsertRequest request, String rawKey);

    void track( Long id, MeetingResolutionTrackRequest request, String rawKey);

    void complete( Long id, MeetingResolutionCompleteRequest request, String rawKey);

    void markOverdue( Long id, MeetingResolutionActionRequest request, String rawKey);

    void cancel( Long id, MeetingResolutionActionRequest request, String rawKey);
}
