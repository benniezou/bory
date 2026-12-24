package com.bory.gad.meeting.booking.vo;

/** 会议安排会议室明细视图。 */
public class MeetingArrangementRoomVO {

    private String id;

    private String arrangementId;

    private String roomId;

    private String layoutId;

    private String startAt;

    private String endAt;

    private Integer capacitySnapshot;

    private String locationSnapshot;

    private String roomStatusSnapshot;

    private String status;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getArrangementId() { return arrangementId; }
    public void setArrangementId(String arrangementId) { this.arrangementId = arrangementId; }
    public String getRoomId() { return roomId; }
    public void setRoomId(String roomId) { this.roomId = roomId; }
    public String getLayoutId() { return layoutId; }
    public void setLayoutId(String layoutId) { this.layoutId = layoutId; }
    public String getStartAt() { return startAt; }
    public void setStartAt(String startAt) { this.startAt = startAt; }
    public String getEndAt() { return endAt; }
    public void setEndAt(String endAt) { this.endAt = endAt; }
    public Integer getCapacitySnapshot() { return capacitySnapshot; }
    public void setCapacitySnapshot(Integer capacitySnapshot) { this.capacitySnapshot = capacitySnapshot; }
    public String getLocationSnapshot() { return locationSnapshot; }
    public void setLocationSnapshot(String locationSnapshot) { this.locationSnapshot = locationSnapshot; }
    public String getRoomStatusSnapshot() { return roomStatusSnapshot; }
    public void setRoomStatusSnapshot(String roomStatusSnapshot) { this.roomStatusSnapshot = roomStatusSnapshot; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
