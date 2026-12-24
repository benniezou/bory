package com.bory.gad.meeting.booking.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * GAD 会议申请会议室需求（gad_meeting_application_room）。
 */
@TableName("gad_meeting_application_room")
public class MeetingApplicationRoom implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("application_id")
    private Long applicationId;

    /** 可为空表示待安排 */
    @TableField("room_id")
    private Long roomId;

    @TableField("location_id")
    private Long locationId;

    @TableField("required_capacity")
    private Integer requiredCapacity;

    @TableField("required_layout")
    private String requiredLayout;

    @TableField("required_equipment")
    private String requiredEquipment;

    @TableField("start_at")
    private LocalDateTime startAt;

    @TableField("end_at")
    private LocalDateTime endAt;

    @TableField("remark")
    private String remark;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getApplicationId() { return applicationId; }
    public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }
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
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
