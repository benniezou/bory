package com.bory.gad.vehicle.operation.dto;

import java.time.LocalDateTime;

/** 车辆行程停靠点输入项（整体替换提交）。 */
public class VehicleTripStopInput {

    private Integer stopSequence;

    private String stopType;

    private Long locationId;

    private String addressSnapshot;

    private LocalDateTime plannedArrivalAt;

    private LocalDateTime actualArrivalAt;

    private LocalDateTime plannedDepartureAt;

    private LocalDateTime actualDepartureAt;

    private String stopDescription;

    public Integer getStopSequence() { return stopSequence; }
    public void setStopSequence(Integer stopSequence) { this.stopSequence = stopSequence; }
    public String getStopType() { return stopType; }
    public void setStopType(String stopType) { this.stopType = stopType; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public String getAddressSnapshot() { return addressSnapshot; }
    public void setAddressSnapshot(String addressSnapshot) { this.addressSnapshot = addressSnapshot; }
    public LocalDateTime getPlannedArrivalAt() { return plannedArrivalAt; }
    public void setPlannedArrivalAt(LocalDateTime plannedArrivalAt) { this.plannedArrivalAt = plannedArrivalAt; }
    public LocalDateTime getActualArrivalAt() { return actualArrivalAt; }
    public void setActualArrivalAt(LocalDateTime actualArrivalAt) { this.actualArrivalAt = actualArrivalAt; }
    public LocalDateTime getPlannedDepartureAt() { return plannedDepartureAt; }
    public void setPlannedDepartureAt(LocalDateTime plannedDepartureAt) { this.plannedDepartureAt = plannedDepartureAt; }
    public LocalDateTime getActualDepartureAt() { return actualDepartureAt; }
    public void setActualDepartureAt(LocalDateTime actualDepartureAt) { this.actualDepartureAt = actualDepartureAt; }
    public String getStopDescription() { return stopDescription; }
    public void setStopDescription(String stopDescription) { this.stopDescription = stopDescription; }
}
