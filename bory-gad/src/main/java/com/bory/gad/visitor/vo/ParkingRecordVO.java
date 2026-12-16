package com.bory.gad.visitor.vo;

/** 停车记录出参。 */
public class ParkingRecordVO {

    private String id;

    private String visitorVehicleId;

    private String parkingLocationId;

    private String parkingSpace;

    private String parkedAt;

    private String departedAt;

    private String parkingStatus;

    private String recordedBy;

    private String remark;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getVisitorVehicleId() { return visitorVehicleId; }
    public void setVisitorVehicleId(String visitorVehicleId) { this.visitorVehicleId = visitorVehicleId; }
    public String getParkingLocationId() { return parkingLocationId; }
    public void setParkingLocationId(String parkingLocationId) { this.parkingLocationId = parkingLocationId; }
    public String getParkingSpace() { return parkingSpace; }
    public void setParkingSpace(String parkingSpace) { this.parkingSpace = parkingSpace; }
    public String getParkedAt() { return parkedAt; }
    public void setParkedAt(String parkedAt) { this.parkedAt = parkedAt; }
    public String getDepartedAt() { return departedAt; }
    public void setDepartedAt(String departedAt) { this.departedAt = departedAt; }
    public String getParkingStatus() { return parkingStatus; }
    public void setParkingStatus(String parkingStatus) { this.parkingStatus = parkingStatus; }
    public String getRecordedBy() { return recordedBy; }
    public void setRecordedBy(String recordedBy) { this.recordedBy = recordedBy; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
