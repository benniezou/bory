package com.bory.gad.vehicle.operation.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 车辆任务（表 gad_vehicle_task，GAD-08 批次3B）。
 *
 * <p>状态机：REGISTERED（已登记）→ ASSIGNED（已指派）→ IN_PROGRESS（执行中）→ COMPLETED（已完成）；
 * REGISTERED/ASSIGNED → CANCELLED（已取消）。注意：该表无 version / created_by 列，
 * requested_by / requested_at 在登记时由后端固定写入操作人与当前时间。
 */
@TableName("gad_vehicle_task")
public class VehicleTask implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("site_id")
    private Long siteId;

    @TableField("task_no")
    private String taskNo;

    @TableField("task_type")
    private String taskType;

    @TableField("task_name")
    private String taskName;

    @TableField("task_description")
    private String taskDescription;

    @TableField("vehicle_id")
    private Long vehicleId;

    @TableField("driver_id")
    private Long driverId;

    @TableField("requested_by")
    private Long requestedBy;

    @TableField("requested_at")
    private LocalDateTime requestedAt;

    @TableField("planned_start_at")
    private LocalDateTime plannedStartAt;

    @TableField("planned_end_at")
    private LocalDateTime plannedEndAt;

    @TableField("start_location_id")
    private Long startLocationId;

    @TableField("end_location_id")
    private Long endLocationId;

    @TableField("task_status")
    private String taskStatus;

    @TableField("confirmed_by")
    private Long confirmedBy;

    @TableField("confirmed_at")
    private LocalDateTime confirmedAt;

    @TableField("remark")
    private String remark;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }
    public String getTaskNo() { return taskNo; }
    public void setTaskNo(String taskNo) { this.taskNo = taskNo; }
    public String getTaskType() { return taskType; }
    public void setTaskType(String taskType) { this.taskType = taskType; }
    public String getTaskName() { return taskName; }
    public void setTaskName(String taskName) { this.taskName = taskName; }
    public String getTaskDescription() { return taskDescription; }
    public void setTaskDescription(String taskDescription) { this.taskDescription = taskDescription; }
    public Long getVehicleId() { return vehicleId; }
    public void setVehicleId(Long vehicleId) { this.vehicleId = vehicleId; }
    public Long getDriverId() { return driverId; }
    public void setDriverId(Long driverId) { this.driverId = driverId; }
    public Long getRequestedBy() { return requestedBy; }
    public void setRequestedBy(Long requestedBy) { this.requestedBy = requestedBy; }
    public LocalDateTime getRequestedAt() { return requestedAt; }
    public void setRequestedAt(LocalDateTime requestedAt) { this.requestedAt = requestedAt; }
    public LocalDateTime getPlannedStartAt() { return plannedStartAt; }
    public void setPlannedStartAt(LocalDateTime plannedStartAt) { this.plannedStartAt = plannedStartAt; }
    public LocalDateTime getPlannedEndAt() { return plannedEndAt; }
    public void setPlannedEndAt(LocalDateTime plannedEndAt) { this.plannedEndAt = plannedEndAt; }
    public Long getStartLocationId() { return startLocationId; }
    public void setStartLocationId(Long startLocationId) { this.startLocationId = startLocationId; }
    public Long getEndLocationId() { return endLocationId; }
    public void setEndLocationId(Long endLocationId) { this.endLocationId = endLocationId; }
    public String getTaskStatus() { return taskStatus; }
    public void setTaskStatus(String taskStatus) { this.taskStatus = taskStatus; }
    public Long getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(Long confirmedBy) { this.confirmedBy = confirmedBy; }
    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
