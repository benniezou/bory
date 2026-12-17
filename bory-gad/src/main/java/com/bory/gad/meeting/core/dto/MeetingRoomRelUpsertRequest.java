package com.bory.gad.meeting.core.dto;

import java.time.LocalDateTime;

/** 会议会议室关联新增/修改请求（gad_meeting_room_rel）。 */
public class MeetingRoomRelUpsertRequest {

    private Long companyId;

    /** 会议ID（修改时如传入必须与原记录一致） */
    private Long meetingId;

    private Long roomId;

    private Long layoutId;

    /** MAIN/BRANCH/WAITING/OTHER，默认 MAIN */
    private String usageType;

    private LocalDateTime startAt;

    private LocalDateTime endAt;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getMeetingId() { return meetingId; }
    public void setMeetingId(Long meetingId) { this.meetingId = meetingId; }
    public Long getRoomId() { return roomId; }
    public void setRoomId(Long roomId) { this.roomId = roomId; }
    public Long getLayoutId() { return layoutId; }
    public void setLayoutId(Long layoutId) { this.layoutId = layoutId; }
    public String getUsageType() { return usageType; }
    public void setUsageType(String usageType) { this.usageType = usageType; }
    public LocalDateTime getStartAt() { return startAt; }
    public void setStartAt(LocalDateTime startAt) { this.startAt = startAt; }
    public LocalDateTime getEndAt() { return endAt; }
    public void setEndAt(LocalDateTime endAt) { this.endAt = endAt; }
}
