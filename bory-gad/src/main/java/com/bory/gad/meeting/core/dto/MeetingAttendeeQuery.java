package com.bory.gad.meeting.core.dto;

/** 参会人员列表查询条件（gad_meeting_attendee）。 */
public class MeetingAttendeeQuery {

    private Long companyId;

    private Long meetingId;

    /** INTERNAL/EXTERNAL */
    private String attendeeType;

    /** HOST/CHAIRMAN/ATTENDEE/OBSERVER/RECORDER */
    private String attendeeRole;

    /** PENDING/INVITED/ACCEPTED/DECLINED/CANCELLED */
    private String invitationStatus;

    /** NOT_CHECKED/PRESENT/LATE/ABSENT/LEAVE */
    private String attendanceStatus;

    /** 匹配姓名/手机号/邮箱 */
    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getMeetingId() { return meetingId; }
    public void setMeetingId(Long meetingId) { this.meetingId = meetingId; }
    public String getAttendeeType() { return attendeeType; }
    public void setAttendeeType(String attendeeType) { this.attendeeType = attendeeType; }
    public String getAttendeeRole() { return attendeeRole; }
    public void setAttendeeRole(String attendeeRole) { this.attendeeRole = attendeeRole; }
    public String getInvitationStatus() { return invitationStatus; }
    public void setInvitationStatus(String invitationStatus) { this.invitationStatus = invitationStatus; }
    public String getAttendanceStatus() { return attendanceStatus; }
    public void setAttendanceStatus(String attendanceStatus) { this.attendanceStatus = attendanceStatus; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
