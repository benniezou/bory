package com.bory.gad.visitor.vo;

import java.util.List;

/** 访客车辆出参（05.9）。 */
public class VehicleVO {

    private String id;


    private String appointmentId;

    private String checkinId;

    private String vehiclePlate;

    private String vehicleType;

    private String vehicleBrand;

    private String vehicleColor;

    private String driverName;

    private String driverMobile;

    private Boolean parkingRequired;

    private String parkingLocationId;

    private String parkingSpace;

    private String entryAt;

    private String exitAt;

    private String recordSource;

    private String vehicleStatus;

    private String remark;

    private String createdBy;

    private String createdAt;

    private String updatedBy;

    private String updatedAt;

    private Integer version;

    private List<ParkingRecordVO> parkingRecords;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getAppointmentId() { return appointmentId; }
    public void setAppointmentId(String appointmentId) { this.appointmentId = appointmentId; }
    public String getCheckinId() { return checkinId; }
    public void setCheckinId(String checkinId) { this.checkinId = checkinId; }
    public String getVehiclePlate() { return vehiclePlate; }
    public void setVehiclePlate(String vehiclePlate) { this.vehiclePlate = vehiclePlate; }
    public String getVehicleType() { return vehicleType; }
    public void setVehicleType(String vehicleType) { this.vehicleType = vehicleType; }
    public String getVehicleBrand() { return vehicleBrand; }
    public void setVehicleBrand(String vehicleBrand) { this.vehicleBrand = vehicleBrand; }
    public String getVehicleColor() { return vehicleColor; }
    public void setVehicleColor(String vehicleColor) { this.vehicleColor = vehicleColor; }
    public String getDriverName() { return driverName; }
    public void setDriverName(String driverName) { this.driverName = driverName; }
    public String getDriverMobile() { return driverMobile; }
    public void setDriverMobile(String driverMobile) { this.driverMobile = driverMobile; }
    public Boolean getParkingRequired() { return parkingRequired; }
    public void setParkingRequired(Boolean parkingRequired) { this.parkingRequired = parkingRequired; }
    public String getParkingLocationId() { return parkingLocationId; }
    public void setParkingLocationId(String parkingLocationId) { this.parkingLocationId = parkingLocationId; }
    public String getParkingSpace() { return parkingSpace; }
    public void setParkingSpace(String parkingSpace) { this.parkingSpace = parkingSpace; }
    public String getEntryAt() { return entryAt; }
    public void setEntryAt(String entryAt) { this.entryAt = entryAt; }
    public String getExitAt() { return exitAt; }
    public void setExitAt(String exitAt) { this.exitAt = exitAt; }
    public String getRecordSource() { return recordSource; }
    public void setRecordSource(String recordSource) { this.recordSource = recordSource; }
    public String getVehicleStatus() { return vehicleStatus; }
    public void setVehicleStatus(String vehicleStatus) { this.vehicleStatus = vehicleStatus; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public List<ParkingRecordVO> getParkingRecords() { return parkingRecords; }
    public void setParkingRecords(List<ParkingRecordVO> parkingRecords) { this.parkingRecords = parkingRecords; }
}
