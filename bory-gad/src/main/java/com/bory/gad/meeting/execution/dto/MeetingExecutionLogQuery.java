package com.bory.gad.meeting.execution.dto;

/** 会议执行日志分页查询条件（gad_meeting_execution_log）。 */
public class MeetingExecutionLogQuery {

    private Long companyId;

    private Long meetingId;

    /** START/PAUSE/RESUME/END/POSTPONE/CANCEL/EXTEND/EXCEPTION */
    private String actionType;

    private Long operatorId;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getMeetingId() { return meetingId; }
    public void setMeetingId(Long meetingId) { this.meetingId = meetingId; }
    public String getActionType() { return actionType; }
    public void setActionType(String actionType) { this.actionType = actionType; }
    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
