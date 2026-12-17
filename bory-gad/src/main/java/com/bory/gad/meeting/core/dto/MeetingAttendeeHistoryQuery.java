package com.bory.gad.meeting.core.dto;

/** 参会人员变更历史查询条件（gad_meeting_attendee_history）。 */
public class MeetingAttendeeHistoryQuery {

    private Long companyId;

    private Long meetingId;

    private Long attendeeId;

    /** ADD/REMOVE/ROLE_CHANGE/STATUS_CHANGE */
    private String changeType;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getMeetingId() { return meetingId; }
    public void setMeetingId(Long meetingId) { this.meetingId = meetingId; }
    public Long getAttendeeId() { return attendeeId; }
    public void setAttendeeId(Long attendeeId) { this.attendeeId = attendeeId; }
    public String getChangeType() { return changeType; }
    public void setChangeType(String changeType) { this.changeType = changeType; }
}
