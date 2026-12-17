package com.bory.gad.meeting.core.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.meeting.core.dto.MeetingInfoActionRequest;
import com.bory.gad.meeting.core.dto.MeetingInfoQuery;
import com.bory.gad.meeting.core.dto.MeetingInfoUpsertRequest;
import com.bory.gad.meeting.core.vo.MeetingInfoVO;

/** GAD-04 批次5C 正式会议主档服务（gad_meeting）。 */
public interface IMeetingInfoService {

    IPage<MeetingInfoVO> page(MeetingInfoQuery query);

    MeetingInfoVO detail(Long companyId, Long id);

    String create(MeetingInfoUpsertRequest request, String rawKey);

    void update(Long id, MeetingInfoUpsertRequest request, String rawKey);

    /** 就绪：PLANNED → READY。 */
    void markReady(Long companyId, Long id, MeetingInfoActionRequest request, String rawKey);

    /** 延期：PLANNED/READY → POSTPONED（必填延期原因）。 */
    void postpone(Long companyId, Long id, MeetingInfoActionRequest request, String rawKey);

    /** 改期：POSTPONED → PLANNED（必填新计划开始/结束时间）。 */
    void reschedule(Long companyId, Long id, MeetingInfoActionRequest request, String rawKey);

    /** 取消：PLANNED/READY/POSTPONED → CANCELLED（必填取消原因）。 */
    void cancel(Long companyId, Long id, MeetingInfoActionRequest request, String rawKey);
}
