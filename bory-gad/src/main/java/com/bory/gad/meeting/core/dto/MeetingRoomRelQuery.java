package com.bory.gad.meeting.core.dto;

/** 会议会议室关联查询条件（gad_meeting_room_rel）。 */
public class MeetingRoomRelQuery {

    private Long companyId;

    private Long meetingId;

    private Long roomId;

    /** MAIN/BRANCH/WAITING/OTHER */
    private String usageType;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getMeetingId() { return meetingId; }
    public void setMeetingId(Long meetingId) { this.meetingId = meetingId; }
    public Long getRoomId() { return roomId; }
    public void setRoomId(Long roomId) { this.roomId = roomId; }
    public String getUsageType() { return usageType; }
    public void setUsageType(String usageType) { this.usageType = usageType; }
}
