package com.bory.gad.meeting.core.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.meeting.core.dto.MeetingAttendeeActionRequest;
import com.bory.gad.meeting.core.dto.MeetingAttendeeAttendanceRequest;
import com.bory.gad.meeting.core.dto.MeetingAttendeeQuery;
import com.bory.gad.meeting.core.dto.MeetingAttendeeRespondRequest;
import com.bory.gad.meeting.core.dto.MeetingAttendeeUpsertRequest;
import com.bory.gad.meeting.core.vo.MeetingAttendeeVO;

/** GAD-04 批次5C 会议参会人员服务（gad_meeting_attendee）。 */
public interface IMeetingAttendeeService {

    IPage<MeetingAttendeeVO> page(MeetingAttendeeQuery query);

    MeetingAttendeeVO detail(Long companyId, Long id);

    String create(MeetingAttendeeUpsertRequest request, String rawKey);

    void update(Long id, MeetingAttendeeUpsertRequest request, String rawKey);

    /** 移除参会人员（同事务追加 REMOVE 变更历史）。 */
    void remove(Long companyId, Long id, String reason, String rawKey);

    /** 邀请：PENDING/INVITED/ACCEPTED/DECLINED → INVITED。 */
    void invite(Long companyId, Long id, MeetingAttendeeActionRequest request, String rawKey);

    /** 响应邀请：ACCEPT（INVITED→ACCEPTED）/ DECLINE（INVITED→DECLINED）/ CANCEL（PENDING/INVITED→CANCELLED）。 */
    void respond(Long companyId, Long id, MeetingAttendeeRespondRequest request, String rawKey);

    /** 签到/迟到/签退/请假/缺席。 */
    void markAttendance(Long companyId, Long id, MeetingAttendeeAttendanceRequest request, String rawKey);
}
