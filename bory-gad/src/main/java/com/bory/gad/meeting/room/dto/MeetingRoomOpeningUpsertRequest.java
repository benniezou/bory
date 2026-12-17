package com.bory.gad.meeting.room.dto;

import java.time.LocalDate;
import java.time.LocalTime;

/** 会议室常规开放时段新增/修改请求。 */
public class MeetingRoomOpeningUpsertRequest {

    private Long id;

    private Long companyId;

    private Long roomId;

    /** 星期 1-7 */
    private Integer weekday;

    private LocalTime startTime;

    private LocalTime endTime;

    private LocalDate effectiveFrom;

    private LocalDate effectiveTo;

    /** 0/1，默认 1 */
    private Integer isOpen;

    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getRoomId() { return roomId; }
    public void setRoomId(Long roomId) { this.roomId = roomId; }
    public Integer getWeekday() { return weekday; }
    public void setWeekday(Integer weekday) { this.weekday = weekday; }
    public LocalTime getStartTime() { return startTime; }
    public void setStartTime(LocalTime startTime) { this.startTime = startTime; }
    public LocalTime getEndTime() { return endTime; }
    public void setEndTime(LocalTime endTime) { this.endTime = endTime; }
    public LocalDate getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(LocalDate effectiveFrom) { this.effectiveFrom = effectiveFrom; }
    public LocalDate getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(LocalDate effectiveTo) { this.effectiveTo = effectiveTo; }
    public Integer getIsOpen() { return isOpen; }
    public void setIsOpen(Integer isOpen) { this.isOpen = isOpen; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
