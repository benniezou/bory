package com.bory.gad.meeting.execution.dto;

/** 会议服务执行记录验收请求。 */
public class MeetingServiceExecutionAcceptRequest {

    private Long companyId;

    /** ACCEPTED/REJECTED（仅 PENDING 可验收） */
    private String acceptanceStatus;

    /** 验收说明（可选） */
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getAcceptanceStatus() { return acceptanceStatus; }
    public void setAcceptanceStatus(String acceptanceStatus) { this.acceptanceStatus = acceptanceStatus; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
