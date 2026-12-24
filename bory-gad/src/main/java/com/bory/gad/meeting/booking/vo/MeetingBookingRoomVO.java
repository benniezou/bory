package com.bory.gad.meeting.booking.vo;

/** 会议预约会议室明细视图。 */
public class MeetingBookingRoomVO {

    private String id;

    private String bookingId;

    private String roomId;

    private String layoutId;

    private Integer expectedCapacity;

    private String startAt;

    private String endAt;

    private String status;

    private String conflictSnapshot;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getBookingId() { return bookingId; }
    public void setBookingId(String bookingId) { this.bookingId = bookingId; }
    public String getRoomId() { return roomId; }
    public void setRoomId(String roomId) { this.roomId = roomId; }
    public String getLayoutId() { return layoutId; }
    public void setLayoutId(String layoutId) { this.layoutId = layoutId; }
    public Integer getExpectedCapacity() { return expectedCapacity; }
    public void setExpectedCapacity(Integer expectedCapacity) { this.expectedCapacity = expectedCapacity; }
    public String getStartAt() { return startAt; }
    public void setStartAt(String startAt) { this.startAt = startAt; }
    public String getEndAt() { return endAt; }
    public void setEndAt(String endAt) { this.endAt = endAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getConflictSnapshot() { return conflictSnapshot; }
    public void setConflictSnapshot(String conflictSnapshot) { this.conflictSnapshot = conflictSnapshot; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
