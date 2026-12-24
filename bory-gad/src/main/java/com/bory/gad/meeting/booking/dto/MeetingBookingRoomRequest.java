package com.bory.gad.meeting.booking.dto;

import java.time.LocalDateTime;

/** 会议预约会议室明细请求（开始/结束时间缺省继承预约主表时间）。 */
public class MeetingBookingRoomRequest {

    private Long roomId;

    private Long layoutId;

    private Integer expectedCapacity;

    private LocalDateTime startAt;

    private LocalDateTime endAt;

    public Long getRoomId() { return roomId; }
    public void setRoomId(Long roomId) { this.roomId = roomId; }
    public Long getLayoutId() { return layoutId; }
    public void setLayoutId(Long layoutId) { this.layoutId = layoutId; }
    public Integer getExpectedCapacity() { return expectedCapacity; }
    public void setExpectedCapacity(Integer expectedCapacity) { this.expectedCapacity = expectedCapacity; }
    public LocalDateTime getStartAt() { return startAt; }
    public void setStartAt(LocalDateTime startAt) { this.startAt = startAt; }
    public LocalDateTime getEndAt() { return endAt; }
    public void setEndAt(LocalDateTime endAt) { this.endAt = endAt; }
}
