package com.bory.gad.meeting.execution.dto;

/** 会议现场异常动作请求（指派/解决/复核关闭）。 */
public class MeetingExceptionActionRequest {

    private Long companyId;

    /** 处理责任人（assign 必填） */
    private Long assignedTo;

    /** 处理结果（resolve 必填） */
    private String resolution;

    /** 说明（assign/verify 可选，用于状态日志） */
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getAssignedTo() { return assignedTo; }
    public void setAssignedTo(Long assignedTo) { this.assignedTo = assignedTo; }
    public String getResolution() { return resolution; }
    public void setResolution(String resolution) { this.resolution = resolution; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
