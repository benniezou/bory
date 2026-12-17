package com.bory.gad.vehicle.operation.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 车辆派车单新增/修改请求。 */
public class VehicleDispatchUpsertRequest {

    private Long id;

    private Long companyId;

    private Long siteId;

    private Long applicationId;

    private Long vehicleId;

    private Long driverId;

    private String dispatchType;

    private String dispatchSource;

    private LocalDate dispatchDate;

    private LocalDateTime plannedDepartureAt;

    private LocalDateTime plannedReturnAt;

    private Long startLocationId;

    private Long destinationLocationId;

    private String dispatchPurpose;

    private String passengerSnapshot;

    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }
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
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
