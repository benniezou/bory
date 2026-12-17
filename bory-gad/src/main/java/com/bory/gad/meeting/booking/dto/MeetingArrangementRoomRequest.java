package com.bory.gad.meeting.booking.dto;

import java.time.LocalDateTime;

/** 会议安排会议室明细请求（开始/结束时间缺省继承来源单据时间）。 */
public class MeetingArrangementRoomRequest {

    private Long roomId;

    private Long layoutId;

    private LocalDateTime startAt;

    private LocalDateTime endAt;

    public Long getRoomId() { return roomId; }
    public void setRoomId(Long roomId) { this.roomId = roomId; }
    public Long getLayoutId() { return layoutId; }
    public void setLayoutId(Long layoutId) { this.layoutId = layoutId; }
    public LocalDateTime getStartAt() { return startAt; }
    public void setStartAt(LocalDateTime startAt) { this.startAt = startAt; }
    public LocalDateTime getEndAt() { return endAt; }
    public void setEndAt(LocalDateTime endAt) { this.endAt = endAt; }
}
