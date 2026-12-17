package com.bory.gad.meeting.booking.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.meeting.booking.dto.MeetingArrangementActionRequest;
import com.bory.gad.meeting.booking.dto.MeetingArrangementQuery;
import com.bory.gad.meeting.booking.dto.MeetingArrangementUpsertRequest;
import com.bory.gad.meeting.booking.vo.MeetingArrangementVO;

/** GAD-04 会议安排服务（会议安排 + 安排会议室明细）。 */
public interface IMeetingArrangementService {

    IPage<MeetingArrangementVO> page(MeetingArrangementQuery query);

    MeetingArrangementVO detail(Long companyId, Long id);

    String create(MeetingArrangementUpsertRequest request, String rawKey);

    void update(Long id, MeetingArrangementUpsertRequest request, String rawKey);

    void confirm(Long companyId, Long id, MeetingArrangementActionRequest request, String rawKey);

    void reject(Long companyId, Long id, MeetingArrangementActionRequest request, String rawKey);
}
