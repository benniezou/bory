package com.bory.gad.meeting.booking.dto;

/** 会议申请列表查询条件。 */
public class MeetingApplicationQuery {

    private Long companyId;

    /** DAILY/MANAGEMENT/PROJECT/SPECIAL/TRAINING/OTHER */
    private String meetingType;

    /** ONLINE/OFFLINE/HYBRID */
    private String meetingMode;

    /** DRAFT/SUBMITTED/APPROVED/REJECTED/RETURNED/ARRANGED/CANCELLED */
    private String status;

    private Long organizerId;

    /** 匹配申请单号/会议主题 */
    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getMeetingType() { return meetingType; }
    public void setMeetingType(String meetingType) { this.meetingType = meetingType; }
    public String getMeetingMode() { return meetingMode; }
    public void setMeetingMode(String meetingMode) { this.meetingMode = meetingMode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getOrganizerId() { return organizerId; }
    public void setOrganizerId(Long organizerId) { this.organizerId = organizerId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
