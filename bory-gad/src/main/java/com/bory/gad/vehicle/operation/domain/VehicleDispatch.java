package com.bory.gad.vehicle.operation.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 车辆派车单（表 gad_vehicle_dispatch，GAD-08 批次3B）。
 *
 * <p>状态机：DRAFT（草稿）→ CONFIRMED（已确认）→ IN_PROGRESS（执行中）→ RETURNED（已归还）→ COMPLETED（已完成）；
 * DRAFT/CONFIRMED → CANCELLED（已取消）。确认时校验同一车辆/驾驶员在重叠时段内不得重复派车（业务规则 09.5 #4），
 * 关联用车申请时同事务推进申请状态 APPROVED → DISPATCHED。注意：该表无 updated_by 列，也无 task_id 列。
 */
@TableName("gad_vehicle_dispatch")
public class VehicleDispatch implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("site_id")
    private Long siteId;

    @TableField("dispatch_no")
    private String dispatchNo;

    @TableField("application_id")
    private Long applicationId;

    @TableField("vehicle_id")
    private Long vehicleId;

    @TableField("driver_id")
    private Long driverId;

    @TableField("dispatch_type")
    private String dispatchType;

    @TableField("dispatch_source")
    private String dispatchSource;

    @TableField("dispatch_date")
    private LocalDate dispatchDate;

    @TableField("planned_departure_at")
    private LocalDateTime plannedDepartureAt;

    @TableField("planned_return_at")
    private LocalDateTime plannedReturnAt;

    @TableField("start_location_id")
    private Long startLocationId;

    @TableField("destination_location_id")
    private Long destinationLocationId;

    @TableField("dispatch_purpose")
    private String dispatchPurpose;

    @TableField("passenger_snapshot")
    private String passengerSnapshot;

    @TableField("dispatch_status")
    private String dispatchStatus;

    @TableField("confirmed_by")
    private Long confirmedBy;

    @TableField("confirmed_at")
    private LocalDateTime confirmedAt;

    @TableField("remark")
    private String remark;

    @TableField("version")
    private Integer version;

    @TableField("created_by")
    private Long createdBy;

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
    public String getDispatchNo() { return dispatchNo; }
    public void setDispatchNo(String dispatchNo) { this.dispatchNo = dispatchNo; }
    public Long getApplicationId() { return applicationId; }
    public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }
    public Long getVehicleId() { return vehicleId; }
    public void setVehicleId(Long vehicleId) { this.vehicleId = vehicleId; }
    public Long getDriverId() { return driverId; }
    public void setDriverId(Long driverId) { this.driverId = driverId; }
    public String getDispatchType() { return dispatchType; }
    public void setDispatchType(String dispatchType) { this.dispatchType = dispatchType; }
    public String getDispatchSource() { return dispatchSource; }
    public void setDispatchSource(String dispatchSource) { this.dispatchSource = dispatchSource; }
    public LocalDate getDispatchDate() { return dispatchDate; }
    public void setDispatchDate(LocalDate dispatchDate) { this.dispatchDate = dispatchDate; }
    public LocalDateTime getPlannedDepartureAt() { return plannedDepartureAt; }
    public void setPlannedDepartureAt(LocalDateTime plannedDepartureAt) { this.plannedDepartureAt = plannedDepartureAt; }
    public LocalDateTime getPlannedReturnAt() { return plannedReturnAt; }
    public void setPlannedReturnAt(LocalDateTime plannedReturnAt) { this.plannedReturnAt = plannedReturnAt; }
    public Long getStartLocationId() { return startLocationId; }
    public void setStartLocationId(Long startLocationId) { this.startLocationId = startLocationId; }
    public Long getDestinationLocationId() { return destinationLocationId; }
    public void setDestinationLocationId(Long destinationLocationId) { this.destinationLocationId = destinationLocationId; }
    public String getDispatchPurpose() { return dispatchPurpose; }
    public void setDispatchPurpose(String dispatchPurpose) { this.dispatchPurpose = dispatchPurpose; }
    public String getPassengerSnapshot() { return passengerSnapshot; }
    public void setPassengerSnapshot(String passengerSnapshot) { this.passengerSnapshot = passengerSnapshot; }
    public String getDispatchStatus() { return dispatchStatus; }
    public void setDispatchStatus(String dispatchStatus) { this.dispatchStatus = dispatchStatus; }
    public Long getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(Long confirmedBy) { this.confirmedBy = confirmedBy; }
    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
