package com.bory.gad.meeting.room.dto;

import java.time.LocalDate;
import java.time.LocalTime;

/** 会议室特殊开放日历新增/修改请求。 */
public class MeetingRoomCalendarUpsertRequest {

    private Long id;

    private Long companyId;

    private Long roomId;

    private LocalDate calendarDate;

    /** OPEN/CLOSED */
    private String calendarType;

    /** OPEN 时必填，与 endTime 成对；CLOSED 时为空 */
    private LocalTime startTime;

    private LocalTime endTime;

    private String reason;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getRoomId() { return roomId; }
    public void setRoomId(Long roomId) { this.roomId = roomId; }
    public LocalDate getCalendarDate() { return calendarDate; }
    public void setCalendarDate(LocalDate calendarDate) { this.calendarDate = calendarDate; }
    public String getCalendarType() { return calendarType; }
    public void setCalendarType(String calendarType) { this.calendarType = calendarType; }
    public LocalTime getStartTime() { return startTime; }
    public void setStartTime(LocalTime startTime) { this.startTime = startTime; }
    public LocalTime getEndTime() { return endTime; }
    public void setEndTime(LocalTime endTime) { this.endTime = endTime; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
