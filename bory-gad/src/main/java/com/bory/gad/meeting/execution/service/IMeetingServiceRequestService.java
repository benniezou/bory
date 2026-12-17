package com.bory.gad.meeting.execution.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.meeting.execution.dto.MeetingServiceRequestActionRequest;
import com.bory.gad.meeting.execution.dto.MeetingServiceRequestQuery;
import com.bory.gad.meeting.execution.dto.MeetingServiceRequestUpsertRequest;
import com.bory.gad.meeting.execution.vo.MeetingServiceRequestVO;

/** GAD-04 批次5D 会议服务申请服务（gad_meeting_service_request / gad_meeting_service_request_line）。 */
public interface IMeetingServiceRequestService {

    IPage<MeetingServiceRequestVO> page(MeetingServiceRequestQuery query);

    MeetingServiceRequestVO detail(Long companyId, Long id);

    String create(MeetingServiceRequestUpsertRequest request, String rawKey);

    void update(Long id, MeetingServiceRequestUpsertRequest request, String rawKey);

    /** 提交：DRAFT → SUBMITTED。 */
    void submit(Long companyId, Long id, String rawKey);

    /** 确认：SUBMITTED → CONFIRMED（确认人不得为申请人）。 */
    void confirm(Long companyId, Long id, MeetingServiceRequestActionRequest request, String rawKey);

    /** 驳回：SUBMITTED → REJECTED（必填原因，写审计/状态日志）。 */
    void reject(Long companyId, Long id, MeetingServiceRequestActionRequest request, String rawKey);

    /** 指派：CONFIRMED/REJECTED/PROCESSING → PROCESSING，写 assigned_to。 */
    void assign(Long companyId, Long id, MeetingServiceRequestActionRequest request, String rawKey);

    /** 开始处理：CONFIRMED/REJECTED → PROCESSING。 */
    void process(Long companyId, Long id, MeetingServiceRequestActionRequest request, String rawKey);

    /** 完成：PROCESSING → COMPLETED，写 completed_at/result_description（必填）。 */
    void complete(Long companyId, Long id, MeetingServiceRequestActionRequest request, String rawKey);

    /** 取消：DRAFT/SUBMITTED/CONFIRMED/PROCESSING → CANCELLED（必填原因，写状态日志）。 */
    void cancel(Long companyId, Long id, MeetingServiceRequestActionRequest request, String rawKey);
}
