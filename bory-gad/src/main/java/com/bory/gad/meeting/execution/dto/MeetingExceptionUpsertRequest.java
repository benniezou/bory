package com.bory.gad.meeting.execution.dto;

import java.time.LocalDateTime;

/** 会议现场异常新增/修改请求（gad_meeting_exception）。 */
public class MeetingExceptionUpsertRequest {

    private Long companyId;

    /** 异常编号由系统自动发号（GAD_MEETING_EXCEPTION），手工传入将被拒绝 */
    private String exceptionNo;

    /** 会议ID（修改时如传入必须与原记录一致） */
    private Long meetingId;

    /** ROOM/EQUIPMENT/ATTENDEE/NETWORK/SERVICE/SAFETY/OTHER */
    private String exceptionType;

    /** LOW/MEDIUM/HIGH/CRITICAL，默认 MEDIUM */
    private String severity;

    private String description;

    /** 发生时间；新增为空默认当前时间 */
    private LocalDateTime occurredAt;

    /** 报告人；新增为空默认当前操作人 */
    private Long reportedBy;

    /** 处理责任人（仅新增时生效；后续通过指派接口变更） */
    private Long assignedTo;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getExceptionNo() { return exceptionNo; }
    public void setExceptionNo(String exceptionNo) { this.exceptionNo = exceptionNo; }
    public Long getMeetingId() { return meetingId; }
    public void setMeetingId(Long meetingId) { this.meetingId = meetingId; }
    public String getExceptionType() { return exceptionType; }
    public void setExceptionType(String exceptionType) { this.exceptionType = exceptionType; }
    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public LocalDateTime getOccurredAt() { return occurredAt; }
    public void setOccurredAt(LocalDateTime occurredAt) { this.occurredAt = occurredAt; }
    public Long getReportedBy() { return reportedBy; }
    public void setReportedBy(Long reportedBy) { this.reportedBy = reportedBy; }
    public Long getAssignedTo() { return assignedTo; }
    public void setAssignedTo(Long assignedTo) { this.assignedTo = assignedTo; }
}
