package com.bory.gad.meeting.execution.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.meeting.execution.dto.MeetingServiceExecutionAcceptRequest;
import com.bory.gad.meeting.execution.dto.MeetingServiceExecutionCompleteRequest;
import com.bory.gad.meeting.execution.dto.MeetingServiceExecutionCreateRequest;
import com.bory.gad.meeting.execution.dto.MeetingServiceExecutionQuery;
import com.bory.gad.meeting.execution.vo.MeetingServiceExecutionVO;

/** GAD-04 批次5D 会议服务执行记录服务（gad_meeting_service_execution）。 */
public interface IMeetingServiceExecutionService {

    IPage<MeetingServiceExecutionVO> page(MeetingServiceExecutionQuery query);

    MeetingServiceExecutionVO detail(Long companyId, Long id);

    /** 创建执行记录：仅 CONFIRMED/PROCESSING 的申请；联动申请为 PROCESSING 并补齐 assigned_to。 */
    String create(MeetingServiceExecutionCreateRequest request, String rawKey);

    /** 完成执行记录：联动申请 PROCESSING → COMPLETED，回填 completed_at/result_description。 */
    void complete(Long companyId, Long id, MeetingServiceExecutionCompleteRequest request, String rawKey);

    /** 验收：仅 PENDING 可验收；验收人不得为执行人；验收驳回时申请 COMPLETED → PROCESSING 重开。 */
    void accept(Long companyId, Long id, MeetingServiceExecutionAcceptRequest request, String rawKey);
}
