package com.bory.gad.vehicle.safety.dto;

import java.time.LocalDateTime;

/** 车辆异常登记新增/修改请求。 */
public class VehicleExceptionUpsertRequest {

    private Long id;

    private Long companyId;

    private Long siteId;

    private Long vehicleId;

    private Long tripId;

    private Long checkRecordId;

    private String exceptionType;

    private String severityLevel;

    private LocalDateTime exceptionAt;

    private String exceptionDescription;

    private Integer stopVehicle;

    private Long maintenanceId;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }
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
    public Long getMaintenanceId() { return maintenanceId; }
    public void setMaintenanceId(Long maintenanceId) { this.maintenanceId = maintenanceId; }
}
