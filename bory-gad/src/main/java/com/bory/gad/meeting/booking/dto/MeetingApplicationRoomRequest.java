package com.bory.gad.meeting.booking.dto;

import java.time.LocalDateTime;

/** 会议申请会议室需求请求（roomId 可空表示待安排）。 */
public class MeetingApplicationRoomRequest {

    private Long roomId;

    private Long locationId;

    /** 最低容量要求 */
    private Integer requiredCapacity;

    /** 期望布局，枚举同会议室布局类型 */
    private String requiredLayout;

    /** 设备需求 JSON */
    private String requiredEquipment;

    private LocalDateTime startAt;

    private LocalDateTime endAt;

    private String remark;

    public Long getRoomId() { return roomId; }
    public void setRoomId(Long roomId) { this.roomId = roomId; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public Integer getRequiredCapacity() { return requiredCapacity; }
    public void setRequiredCapacity(Integer requiredCapacity) { this.requiredCapacity = requiredCapacity; }
    public String getRequiredLayout() { return requiredLayout; }
    public void setRequiredLayout(String requiredLayout) { this.requiredLayout = requiredLayout; }
    public String getRequiredEquipment() { return requiredEquipment; }
    public void setRequiredEquipment(String requiredEquipment) { this.requiredEquipment = requiredEquipment; }
    public LocalDateTime getStartAt() { return startAt; }
    public void setStartAt(LocalDateTime startAt) { this.startAt = startAt; }
    public LocalDateTime getEndAt() { return endAt; }
    public void setEndAt(LocalDateTime endAt) { this.endAt = endAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
