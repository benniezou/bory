package com.bory.gad.meeting.booking.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.meeting.booking.dto.MeetingApplicationActionRequest;
import com.bory.gad.meeting.booking.dto.MeetingApplicationQuery;
import com.bory.gad.meeting.booking.dto.MeetingApplicationReviewRequest;
import com.bory.gad.meeting.booking.dto.MeetingApplicationUpsertRequest;
import com.bory.gad.meeting.booking.vo.MeetingApplicationVO;

/** GAD-04 会议申请服务（会议申请 + 申请会议室需求）。 */
public interface IMeetingApplicationService {

    IPage<MeetingApplicationVO> page(MeetingApplicationQuery query);

    MeetingApplicationVO detail(Long companyId, Long id);

    String create(MeetingApplicationUpsertRequest request, String rawKey);

    void update(Long id, MeetingApplicationUpsertRequest request, String rawKey);

    void submit(Long companyId, Long id, String rawKey);

    void review(Long companyId, Long id, MeetingApplicationReviewRequest request, String rawKey);

    void arrange(Long companyId, Long id, MeetingApplicationActionRequest request, String rawKey);

    void cancel(Long companyId, Long id, MeetingApplicationActionRequest request, String rawKey);
}
