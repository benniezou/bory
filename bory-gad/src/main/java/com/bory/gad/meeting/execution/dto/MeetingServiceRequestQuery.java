package com.bory.gad.meeting.execution.dto;

/** 会议服务申请分页查询条件（gad_meeting_service_request）。 */
public class MeetingServiceRequestQuery {

    private Long companyId;

    private Long meetingId;

    /** EQUIPMENT/REFRESHMENT/CATERING/ROOM_SETUP/ONSITE_SUPPORT/OTHER */
    private String serviceType;

    /** DRAFT/SUBMITTED/CONFIRMED/REJECTED/PROCESSING/COMPLETED/CANCELLED */
    private String status;

    private Long requestedBy;

    private Long assignedTo;

    /** 匹配服务申请单号/服务要求 */
    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getMeetingId() { return meetingId; }
    public void setMeetingId(Long meetingId) { this.meetingId = meetingId; }
    public String getServiceType() { return serviceType; }
    public void setServiceType(String serviceType) { this.serviceType = serviceType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getRequestedBy() { return requestedBy; }
    public void setRequestedBy(Long requestedBy) { this.requestedBy = requestedBy; }
    public Long getAssignedTo() { return assignedTo; }
    public void setAssignedTo(Long assignedTo) { this.assignedTo = assignedTo; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
