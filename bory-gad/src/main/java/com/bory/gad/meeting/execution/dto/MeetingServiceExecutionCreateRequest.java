package com.bory.gad.meeting.execution.dto;

import java.time.LocalDateTime;

/** 会议服务执行记录创建请求（gad_meeting_service_execution）。 */
public class MeetingServiceExecutionCreateRequest {

    private Long companyId;

    private Long requestId;

    /** 执行记录编号由系统自动发号（GAD_MEETING_SERVICE_EXECUTION），手工传入将被拒绝 */
    private String executionNo;

    /** 执行人；为空时默认当前操作人 */
    private Long executorId;

    /** 开始时间；为空时默认当前时间 */
    private LocalDateTime startedAt;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getRequestId() { return requestId; }
    public void setRequestId(Long requestId) { this.requestId = requestId; }
    public String getExecutionNo() { return executionNo; }
    public void setExecutionNo(String executionNo) { this.executionNo = executionNo; }
    public Long getExecutorId() { return executorId; }
    public void setExecutorId(Long executorId) { this.executorId = executorId; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }
}
