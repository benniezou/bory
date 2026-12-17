package com.bory.gad.meeting.booking.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * GAD 预约会议室明细（gad_meeting_booking_room）。
 */
@TableName("gad_meeting_booking_room")
public class MeetingBookingRoom implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("booking_id")
    private Long bookingId;

    @TableField("room_id")
    private Long roomId;

    @TableField("layout_id")
    private Long layoutId;

    @TableField("expected_capacity")
    private Integer expectedCapacity;

    @TableField("start_at")
    private LocalDateTime startAt;

    @TableField("end_at")
    private LocalDateTime endAt;

    /** PENDING/CONFIRMED/REJECTED/CANCELLED */
    @TableField("status")
    private String status;

    @TableField("conflict_snapshot")
    private String conflictSnapshot;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getBookingId() { return bookingId; }
    public void setBookingId(Long bookingId) { this.bookingId = bookingId; }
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
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getConflictSnapshot() { return conflictSnapshot; }
    public void setConflictSnapshot(String conflictSnapshot) { this.conflictSnapshot = conflictSnapshot; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
