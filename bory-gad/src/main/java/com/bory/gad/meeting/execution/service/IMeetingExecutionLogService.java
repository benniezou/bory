package com.bory.gad.meeting.execution.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.meeting.execution.dto.MeetingExecutionActionRequest;
import com.bory.gad.meeting.execution.dto.MeetingExecutionLogQuery;
import com.bory.gad.meeting.execution.vo.MeetingExecutionLogVO;

/** GAD-04 批次5D 会议执行日志与正式会议执行动作服务（gad_meeting_execution_log，联动 5C gad_meeting）。 */
public interface IMeetingExecutionLogService {

    IPage<MeetingExecutionLogVO> page(MeetingExecutionLogQuery query);

    MeetingExecutionLogVO detail(Long companyId, Long id);

    /** 开始：READY/PLANNED → IN_PROGRESS，写 actual_start_at。 */
    String start(Long companyId, Long meetingId, MeetingExecutionActionRequest request, String rawKey);

    /** 暂停：IN_PROGRESS → PAUSED。 */
    String pause(Long companyId, Long meetingId, MeetingExecutionActionRequest request, String rawKey);

    /** 恢复：PAUSED → IN_PROGRESS。 */
    String resume(Long companyId, Long meetingId, MeetingExecutionActionRequest request, String rawKey);

    /** 结束：IN_PROGRESS/PAUSED → COMPLETED，写 actual_end_at。 */
    String end(Long companyId, Long meetingId, MeetingExecutionActionRequest request, String rawKey);

    /** 延期：PLANNED/READY → POSTPONED（必填原因，写 postpone_reason）。 */
    String postpone(Long companyId, Long meetingId, MeetingExecutionActionRequest request, String rawKey);

    /** 取消：PLANNED/READY/POSTPONED/IN_PROGRESS/PAUSED → CANCELLED（必填原因，写 cancel_reason）。 */
    String cancel(Long companyId, Long meetingId, MeetingExecutionActionRequest request, String rawKey);

    /** 延长：extension_minutes > 0，延长 planned_end_at 且保证晚于开始时间。 */
    String extend(Long companyId, Long meetingId, MeetingExecutionActionRequest request, String rawKey);

    /** 现场异常登记：仅写执行日志（before/after 均为当前状态），终态会议亦允许登记。 */
    String recordException(Long companyId, Long meetingId, MeetingExecutionActionRequest request, String rawKey);

    /** 通用执行日志登记：按请求 actionType 仅写日志不改会议状态，终态会议亦允许登记。 */
    String record(Long companyId, Long meetingId, MeetingExecutionActionRequest request, String rawKey);
}
