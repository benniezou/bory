package com.bory.gad.meeting.execution.dto;

/** 会议现场异常分页查询条件（gad_meeting_exception）。 */
public class MeetingExceptionQuery {

    private Long companyId;

    private Long meetingId;

    /** OPEN/PROCESSING/RESOLVED/CLOSED */
    private String status;

    /** LOW/MEDIUM/HIGH/CRITICAL */
    private String severity;

    /** ROOM/EQUIPMENT/ATTENDEE/NETWORK/SERVICE/SAFETY/OTHER */
    private String exceptionType;

    private Long assignedTo;

    /** 匹配异常编号/异常描述 */
    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getMeetingId() { return meetingId; }
    public void setMeetingId(Long meetingId) { this.meetingId = meetingId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }
    public String getExceptionType() { return exceptionType; }
    public void setExceptionType(String exceptionType) { this.exceptionType = exceptionType; }
    public Long getAssignedTo() { return assignedTo; }
    public void setAssignedTo(Long assignedTo) { this.assignedTo = assignedTo; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
