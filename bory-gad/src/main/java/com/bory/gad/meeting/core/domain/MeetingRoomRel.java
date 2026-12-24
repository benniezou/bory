package com.bory.gad.meeting.core.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * GAD 会议会议室关联（gad_meeting_room_rel）：一场会议可使用多个会议室。
 *
 * <p>唯一键 (meeting_id, room_id, start_at)；会议室名称/地点/容量在写入时从 5A 会议室主档快照。
 */
@TableName("gad_meeting_room_rel")
public class MeetingRoomRel implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("meeting_id")
    private Long meetingId;

    @TableField("room_id")
    private Long roomId;

    @TableField("layout_id")
    private Long layoutId;

    /** MAIN/BRANCH/WAITING/OTHER */
    @TableField("usage_type")
    private String usageType;

    @TableField("start_at")
    private LocalDateTime startAt;

    @TableField("end_at")
    private LocalDateTime endAt;

    @TableField("room_name_snapshot")
    private String roomNameSnapshot;

    @TableField("location_snapshot")
    private Long locationSnapshot;

    @TableField("capacity_snapshot")
    private Integer capacitySnapshot;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getMeetingId() { return meetingId; }
    public void setMeetingId(Long meetingId) { this.meetingId = meetingId; }
    public Long getRoomId() { return roomId; }
    public void setRoomId(Long roomId) { this.roomId = roomId; }
    public Long getLayoutId() { return layoutId; }
    public void setLayoutId(Long layoutId) { this.layoutId = layoutId; }
    public String getUsageType() { return usageType; }
    public void setUsageType(String usageType) { this.usageType = usageType; }
    public LocalDateTime getStartAt() { return startAt; }
    public void setStartAt(LocalDateTime startAt) { this.startAt = startAt; }
    public LocalDateTime getEndAt() { return endAt; }
    public void setEndAt(LocalDateTime endAt) { this.endAt = endAt; }
    public String getRoomNameSnapshot() { return roomNameSnapshot; }
    public void setRoomNameSnapshot(String roomNameSnapshot) { this.roomNameSnapshot = roomNameSnapshot; }
    public Long getLocationSnapshot() { return locationSnapshot; }
    public void setLocationSnapshot(Long locationSnapshot) { this.locationSnapshot = locationSnapshot; }
    public Integer getCapacitySnapshot() { return capacitySnapshot; }
    public void setCapacitySnapshot(Integer capacitySnapshot) { this.capacitySnapshot = capacitySnapshot; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
