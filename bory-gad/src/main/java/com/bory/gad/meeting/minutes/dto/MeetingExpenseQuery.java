package com.bory.gad.meeting.minutes.dto;

/** 会议费用登记分页查询条件（gad_meeting_expense）。 */
public class MeetingExpenseQuery {

    private Long companyId;

    private Long meetingId;

    /** VENUE/CATERING/TRANSPORT/EQUIPMENT/SUPPLIES/SERVICE/OTHER */
    private String expenseType;

    /** DRAFT/SUBMITTED/CONFIRMED/REJECTED/CANCELLED */
    private String registrationStatus;

    /** PENDING/SYNCED/FAILED/REVERSED */
    private String gad10CollectStatus;

    /** 匹配费用登记编号/费用说明 */
    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getMeetingId() { return meetingId; }
    public void setMeetingId(Long meetingId) { this.meetingId = meetingId; }
    public String getExpenseType() { return expenseType; }
    public void setExpenseType(String expenseType) { this.expenseType = expenseType; }
    public String getRegistrationStatus() { return registrationStatus; }
    public void setRegistrationStatus(String registrationStatus) { this.registrationStatus = registrationStatus; }
    public String getGad10CollectStatus() { return gad10CollectStatus; }
    public void setGad10CollectStatus(String gad10CollectStatus) { this.gad10CollectStatus = gad10CollectStatus; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
