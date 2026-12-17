package com.bory.gad.meeting.booking.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.meeting.booking.dto.MeetingBookingActionRequest;
import com.bory.gad.meeting.booking.dto.MeetingBookingQuery;
import com.bory.gad.meeting.booking.dto.MeetingBookingReviewRequest;
import com.bory.gad.meeting.booking.dto.MeetingBookingUpsertRequest;
import com.bory.gad.meeting.booking.vo.MeetingBookingVO;

/** GAD-04 会议预约服务（会议预约 + 预约会议室明细）。 */
public interface IMeetingBookingService {

    IPage<MeetingBookingVO> page(MeetingBookingQuery query);

    MeetingBookingVO detail(Long companyId, Long id);

    String create(MeetingBookingUpsertRequest request, String rawKey);

    void update(Long id, MeetingBookingUpsertRequest request, String rawKey);

    void submit(Long companyId, Long id, String rawKey);

    void review(Long companyId, Long id, MeetingBookingReviewRequest request, String rawKey);

    void cancel(Long companyId, Long id, MeetingBookingActionRequest request, String rawKey);

    void complete(Long companyId, Long id, MeetingBookingActionRequest request, String rawKey);
}
