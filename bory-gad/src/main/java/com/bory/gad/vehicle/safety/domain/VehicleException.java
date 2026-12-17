package com.bory.gad.vehicle.safety.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 车辆异常及故障登记实体（gad_vehicle_exception）。
 *
 * <p>状态机：OPEN → PROCESSING → RESOLVED → CLOSED；CLOSED 终态不可修改。
 */
@TableName("gad_vehicle_exception")
public class VehicleException implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("site_id")
    private Long siteId;

    @TableField("exception_no")
    private String exceptionNo;

    @TableField("vehicle_id")
    private Long vehicleId;

    @TableField("trip_id")
    private Long tripId;

    @TableField("check_record_id")
    private Long checkRecordId;

    @TableField("exception_type")
    private String exceptionType;

    @TableField("severity_level")
    private String severityLevel;

    @TableField("exception_at")
    private LocalDateTime exceptionAt;

    @TableField("exception_description")
    private String exceptionDescription;

    @TableField("stop_vehicle")
    private Integer stopVehicle;

    @TableField("handling_status")
    private String handlingStatus;

    @TableField("maintenance_id")
    private Long maintenanceId;

    @TableField("responsible_id")
    private Long responsibleId;

    @TableField("resolved_at")
    private LocalDateTime resolvedAt;

    @TableField("resolution")
    private String resolution;

    @TableField("reported_by")
    private Long reportedBy;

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
    public String getExceptionNo() { return exceptionNo; }
    public void setExceptionNo(String exceptionNo) { this.exceptionNo = exceptionNo; }
    public Long getVehicleId() { return vehicleId; }
    public void setVehicleId(Long vehicleId) { this.vehicleId = vehicleId; }
    public Long getTripId() { return tripId; }
    public void setTripId(Long tripId) { this.tripId = tripId; }
    public Long getCheckRecordId() { return checkRecordId; }
    public void setCheckRecordId(Long checkRecordId) { this.checkRecordId = checkRecordId; }
    public String getExceptionType() { return exceptionType; }
    public void setExceptionType(String exceptionType) { this.exceptionType = exceptionType; }
    public String getSeverityLevel() { return severityLevel; }
    public void setSeverityLevel(String severityLevel) { this.severityLevel = severityLevel; }
    public LocalDateTime getExceptionAt() { return exceptionAt; }
    public void setExceptionAt(LocalDateTime exceptionAt) { this.exceptionAt = exceptionAt; }
    public String getExceptionDescription() { return exceptionDescription; }
    public void setExceptionDescription(String exceptionDescription) { this.exceptionDescription = exceptionDescription; }
    public Integer getStopVehicle() { return stopVehicle; }
    public void setStopVehicle(Integer stopVehicle) { this.stopVehicle = stopVehicle; }
    public String getHandlingStatus() { return handlingStatus; }
    public void setHandlingStatus(String handlingStatus) { this.handlingStatus = handlingStatus; }
    public Long getMaintenanceId() { return maintenanceId; }
    public void setMaintenanceId(Long maintenanceId) { this.maintenanceId = maintenanceId; }
    public Long getResponsibleId() { return responsibleId; }
    public void setResponsibleId(Long responsibleId) { this.responsibleId = responsibleId; }
    public LocalDateTime getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(LocalDateTime resolvedAt) { this.resolvedAt = resolvedAt; }
    public String getResolution() { return resolution; }
    public void setResolution(String resolution) { this.resolution = resolution; }
    public Long getReportedBy() { return reportedBy; }
    public void setReportedBy(Long reportedBy) { this.reportedBy = reportedBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
