package com.bory.gad.meeting.core.vo;

/** 会议会议室关联视图。 */
public class MeetingRoomRelVO {

    private String id;

    private String meetingId;

    private String roomId;

    private String layoutId;

    private String usageType;

    private String startAt;

    private String endAt;

    private String roomNameSnapshot;

    private String locationSnapshot;

    private Integer capacitySnapshot;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getMeetingId() { return meetingId; }
    public void setMeetingId(String meetingId) { this.meetingId = meetingId; }
    public String getRoomId() { return roomId; }
    public void setRoomId(String roomId) { this.roomId = roomId; }
    public String getLayoutId() { return layoutId; }
    public void setLayoutId(String layoutId) { this.layoutId = layoutId; }
    public String getUsageType() { return usageType; }
    public void setUsageType(String usageType) { this.usageType = usageType; }
    public String getStartAt() { return startAt; }
    public void setStartAt(String startAt) { this.startAt = startAt; }
    public String getEndAt() { return endAt; }
    public void setEndAt(String endAt) { this.endAt = endAt; }
    public String getRoomNameSnapshot() { return roomNameSnapshot; }
    public void setRoomNameSnapshot(String roomNameSnapshot) { this.roomNameSnapshot = roomNameSnapshot; }
    public String getLocationSnapshot() { return locationSnapshot; }
    public void setLocationSnapshot(String locationSnapshot) { this.locationSnapshot = locationSnapshot; }
    public Integer getCapacitySnapshot() { return capacitySnapshot; }
    public void setCapacitySnapshot(Integer capacitySnapshot) { this.capacitySnapshot = capacitySnapshot; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
