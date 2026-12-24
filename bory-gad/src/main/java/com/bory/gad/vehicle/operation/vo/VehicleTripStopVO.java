package com.bory.gad.vehicle.operation.vo;

/** 车辆行程停靠点出参。 */
public class VehicleTripStopVO {

    private String id;

    private String tripId;

    private Integer stopSequence;

    private String stopType;

    private String locationId;

    private String addressSnapshot;

    private String plannedArrivalAt;

    private String actualArrivalAt;

    private String plannedDepartureAt;

    private String actualDepartureAt;

    private String stopDescription;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTripId() { return tripId; }
    public void setTripId(String tripId) { this.tripId = tripId; }
    public Integer getStopSequence() { return stopSequence; }
    public void setStopSequence(Integer stopSequence) { this.stopSequence = stopSequence; }
    public String getStopType() { return stopType; }
    public void setStopType(String stopType) { this.stopType = stopType; }
    public String getLocationId() { return locationId; }
    public void setLocationId(String locationId) { this.locationId = locationId; }
    public String getAddressSnapshot() { return addressSnapshot; }
    public void setAddressSnapshot(String addressSnapshot) { this.addressSnapshot = addressSnapshot; }
    public String getPlannedArrivalAt() { return plannedArrivalAt; }
    public void setPlannedArrivalAt(String plannedArrivalAt) { this.plannedArrivalAt = plannedArrivalAt; }
    public String getActualArrivalAt() { return actualArrivalAt; }
    public void setActualArrivalAt(String actualArrivalAt) { this.actualArrivalAt = actualArrivalAt; }
    public String getPlannedDepartureAt() { return plannedDepartureAt; }
    public void setPlannedDepartureAt(String plannedDepartureAt) { this.plannedDepartureAt = plannedDepartureAt; }
    public String getActualDepartureAt() { return actualDepartureAt; }
    public void setActualDepartureAt(String actualDepartureAt) { this.actualDepartureAt = actualDepartureAt; }
    public String getStopDescription() { return stopDescription; }
    public void setStopDescription(String stopDescription) { this.stopDescription = stopDescription; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
