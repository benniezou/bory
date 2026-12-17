package com.bory.gad.meeting.core.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.meeting.core.dto.MeetingNotificationActionRequest;
import com.bory.gad.meeting.core.dto.MeetingNotificationCreateRequest;
import com.bory.gad.meeting.core.dto.MeetingNotificationQuery;
import com.bory.gad.meeting.core.vo.MeetingNotificationVO;

/** GAD-04 批次5C 会议通知记录服务（gad_meeting_notification，不执行真实发送）。 */
public interface IMeetingNotificationService {

    IPage<MeetingNotificationVO> page(MeetingNotificationQuery query);

    MeetingNotificationVO detail(Long companyId, Long id);

    String create(MeetingNotificationCreateRequest request, String rawKey);

    /** 标记已发送：PENDING → SENT，写 sent_at。 */
    void markSent(Long companyId, Long id, MeetingNotificationActionRequest request, String rawKey);

    /** 标记发送失败：PENDING → FAILED（必填 failure_reason）。 */
    void markFailed(Long companyId, Long id, MeetingNotificationActionRequest request, String rawKey);

    /** 取消通知：PENDING → CANCELLED（仅 PENDING 可取消）。 */
    void cancel(Long companyId, Long id, MeetingNotificationActionRequest request, String rawKey);
}
