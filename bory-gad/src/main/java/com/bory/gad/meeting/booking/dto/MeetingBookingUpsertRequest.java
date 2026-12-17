package com.bory.gad.meeting.booking.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 会议预约新增/修改请求（gad_meeting_booking + gad_meeting_booking_room）。 */
public class MeetingBookingUpsertRequest {

    private Long companyId;

    /** 预约单号由系统发号，手工传入将被拒绝 */
    private String bookingNo;

    /** FIXED/TEMPORARY */
    private String bookingType;

    private Long applicantDeptId;

    private String meetingSubject;

    private String meetingType;

    /** ONLINE/OFFLINE/HYBRID，缺省 OFFLINE */
    private String meetingMode;

    private Integer expectedAttendeeCount;

    private LocalDateTime startAt;

    private LocalDateTime endAt;

    /** NONE/DAILY/WEEKLY/MONTHLY，缺省 NONE */
    private String recurrenceType;

    /** 周期预约规则 JSON；周期非 NONE 时必填且必须是合法 JSON */
    private String recurrenceConfig;

    /** 预约会议室明细（新增必填非空；修改时非空则整体替换） */
    private List<MeetingBookingRoomRequest> rooms;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getBookingNo() { return bookingNo; }
    public void setBookingNo(String bookingNo) { this.bookingNo = bookingNo; }
    public String getBookingType() { return bookingType; }
    public void setBookingType(String bookingType) { this.bookingType = bookingType; }
    public Long getApplicantDeptId() { return applicantDeptId; }
    public void setApplicantDeptId(Long applicantDeptId) { this.applicantDeptId = applicantDeptId; }
    public String getMeetingSubject() { return meetingSubject; }
    public void setMeetingSubject(String meetingSubject) { this.meetingSubject = meetingSubject; }
    public String getMeetingType() { return meetingType; }
    public void setMeetingType(String meetingType) { this.meetingType = meetingType; }
    public String getMeetingMode() { return meetingMode; }
    public void setMeetingMode(String meetingMode) { this.meetingMode = meetingMode; }
    public Integer getExpectedAttendeeCount() { return expectedAttendeeCount; }
    public void setExpectedAttendeeCount(Integer expectedAttendeeCount) { this.expectedAttendeeCount = expectedAttendeeCount; }
    public LocalDateTime getStartAt() { return startAt; }
    public void setStartAt(LocalDateTime startAt) { this.startAt = startAt; }
    public LocalDateTime getEndAt() { return endAt; }
    public void setEndAt(LocalDateTime endAt) { this.endAt = endAt; }
    public String getRecurrenceType() { return recurrenceType; }
    public void setRecurrenceType(String recurrenceType) { this.recurrenceType = recurrenceType; }
    public String getRecurrenceConfig() { return recurrenceConfig; }
    public void setRecurrenceConfig(String recurrenceConfig) { this.recurrenceConfig = recurrenceConfig; }
    public List<MeetingBookingRoomRequest> getRooms() { return rooms; }
    public void setRooms(List<MeetingBookingRoomRequest> rooms) { this.rooms = rooms; }
}
