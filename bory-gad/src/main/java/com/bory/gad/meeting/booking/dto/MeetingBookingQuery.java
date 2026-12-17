package com.bory.gad.meeting.booking.dto;

/** 会议预约列表查询条件。 */
public class MeetingBookingQuery {

    private Long companyId;

    /** FIXED/TEMPORARY */
    private String bookingType;

    /** DRAFT/SUBMITTED/CONFIRMED/REJECTED/CANCELLED/COMPLETED */
    private String status;

    /** ONLINE/OFFLINE/HYBRID */
    private String meetingMode;

    private Long applicantId;

    /** 匹配预约单号/会议主题 */
    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getBookingType() { return bookingType; }
    public void setBookingType(String bookingType) { this.bookingType = bookingType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getMeetingMode() { return meetingMode; }
    public void setMeetingMode(String meetingMode) { this.meetingMode = meetingMode; }
    public Long getApplicantId() { return applicantId; }
    public void setApplicantId(Long applicantId) { this.applicantId = applicantId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
