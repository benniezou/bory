package com.bory.gad.meeting.booking.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * GAD 会议安排会议室明细（gad_meeting_arrangement_room）。
 */
@TableName("gad_meeting_arrangement_room")
public class MeetingArrangementRoom implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("arrangement_id")
    private Long arrangementId;

    @TableField("room_id")
    private Long roomId;

    @TableField("layout_id")
    private Long layoutId;

    @TableField("start_at")
    private LocalDateTime startAt;

    @TableField("end_at")
    private LocalDateTime endAt;

    @TableField("capacity_snapshot")
    private Integer capacitySnapshot;

    @TableField("location_snapshot")
    private Long locationSnapshot;

    @TableField("room_status_snapshot")
    private String roomStatusSnapshot;

    /** ARRANGED/CONFIRMED/CANCELLED */
    @TableField("status")
    private String status;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getArrangementId() { return arrangementId; }
    public void setArrangementId(Long arrangementId) { this.arrangementId = arrangementId; }
    public Long getRoomId() { return roomId; }
    public void setRoomId(Long roomId) { this.roomId = roomId; }
    public Long getLayoutId() { return layoutId; }
    public void setLayoutId(Long layoutId) { this.layoutId = layoutId; }
    public LocalDateTime getStartAt() { return startAt; }
    public void setStartAt(LocalDateTime startAt) { this.startAt = startAt; }
    public LocalDateTime getEndAt() { return endAt; }
    public void setEndAt(LocalDateTime endAt) { this.endAt = endAt; }
    public Integer getCapacitySnapshot() { return capacitySnapshot; }
    public void setCapacitySnapshot(Integer capacitySnapshot) { this.capacitySnapshot = capacitySnapshot; }
    public Long getLocationSnapshot() { return locationSnapshot; }
    public void setLocationSnapshot(Long locationSnapshot) { this.locationSnapshot = locationSnapshot; }
    public String getRoomStatusSnapshot() { return roomStatusSnapshot; }
    public void setRoomStatusSnapshot(String roomStatusSnapshot) { this.roomStatusSnapshot = roomStatusSnapshot; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
