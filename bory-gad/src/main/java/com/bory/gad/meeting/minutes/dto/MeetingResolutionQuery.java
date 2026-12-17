package com.bory.gad.meeting.minutes.dto;

/** 会议决议分页查询条件（gad_meeting_resolution）。 */
public class MeetingResolutionQuery {

    private Long companyId;

    private Long meetingId;

    /** OPEN/IN_PROGRESS/COMPLETED/OVERDUE/CANCELLED */
    private String status;

    /** LOW/NORMAL/HIGH/URGENT */
    private String priority;

    private Long responsibleEmployeeId;

    private Long responsibleDeptId;

    /** 匹配决议编号/决议标题/决议内容 */
    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getMeetingId() { return meetingId; }
    public void setMeetingId(Long meetingId) { this.meetingId = meetingId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
    public Long getResponsibleEmployeeId() { return responsibleEmployeeId; }
    public void setResponsibleEmployeeId(Long responsibleEmployeeId) { this.responsibleEmployeeId = responsibleEmployeeId; }
    public Long getResponsibleDeptId() { return responsibleDeptId; }
    public void setResponsibleDeptId(Long responsibleDeptId) { this.responsibleDeptId = responsibleDeptId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
