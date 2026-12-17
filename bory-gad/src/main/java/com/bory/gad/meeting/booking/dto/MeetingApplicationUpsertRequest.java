package com.bory.gad.meeting.booking.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 会议申请新增/修改请求（gad_meeting_application + gad_meeting_application_room）。 */
public class MeetingApplicationUpsertRequest {

    private Long companyId;

    /** 申请单号由系统发号，手工传入将被拒绝 */
    private String applicationNo;

    private String meetingSubject;

    /** DAILY/MANAGEMENT/PROJECT/SPECIAL/TRAINING/OTHER */
    private String meetingType;

    /** ONLINE/OFFLINE/HYBRID */
    private String meetingMode;

    private Long organizerDeptId;

    private LocalDateTime expectedStartAt;

    private LocalDateTime expectedEndAt;

    private Integer expectedAttendeeCount;

    private String meetingPurpose;

    /** 会议议程 JSON */
    private String agenda;

    private String onlinePlatform;

    private String onlineMeetingUrl;

    /** 会议室需求（新增可空；修改时非空则整体替换，空数组表示清空） */
    private List<MeetingApplicationRoomRequest> rooms;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getApplicationNo() { return applicationNo; }
    public void setApplicationNo(String applicationNo) { this.applicationNo = applicationNo; }
    public String getMeetingSubject() { return meetingSubject; }
    public void setMeetingSubject(String meetingSubject) { this.meetingSubject = meetingSubject; }
    public String getMeetingType() { return meetingType; }
    public void setMeetingType(String meetingType) { this.meetingType = meetingType; }
    public String getMeetingMode() { return meetingMode; }
    public void setMeetingMode(String meetingMode) { this.meetingMode = meetingMode; }
    public Long getOrganizerDeptId() { return organizerDeptId; }
    public void setOrganizerDeptId(Long organizerDeptId) { this.organizerDeptId = organizerDeptId; }
    public LocalDateTime getExpectedStartAt() { return expectedStartAt; }
    public void setExpectedStartAt(LocalDateTime expectedStartAt) { this.expectedStartAt = expectedStartAt; }
    public LocalDateTime getExpectedEndAt() { return expectedEndAt; }
    public void setExpectedEndAt(LocalDateTime expectedEndAt) { this.expectedEndAt = expectedEndAt; }
    public Integer getExpectedAttendeeCount() { return expectedAttendeeCount; }
    public void setExpectedAttendeeCount(Integer expectedAttendeeCount) { this.expectedAttendeeCount = expectedAttendeeCount; }
    public String getMeetingPurpose() { return meetingPurpose; }
    public void setMeetingPurpose(String meetingPurpose) { this.meetingPurpose = meetingPurpose; }
    public String getAgenda() { return agenda; }
    public void setAgenda(String agenda) { this.agenda = agenda; }
    public String getOnlinePlatform() { return onlinePlatform; }
    public void setOnlinePlatform(String onlinePlatform) { this.onlinePlatform = onlinePlatform; }
    public String getOnlineMeetingUrl() { return onlineMeetingUrl; }
    public void setOnlineMeetingUrl(String onlineMeetingUrl) { this.onlineMeetingUrl = onlineMeetingUrl; }
    public List<MeetingApplicationRoomRequest> getRooms() { return rooms; }
    public void setRooms(List<MeetingApplicationRoomRequest> rooms) { this.rooms = rooms; }
}
