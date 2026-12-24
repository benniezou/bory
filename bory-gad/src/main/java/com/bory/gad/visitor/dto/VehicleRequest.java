package com.bory.gad.visitor.dto;

/** 访客车辆登记请求（05.9 车辆登记）。 */
public class VehicleRequest {


    /** 来访单ID（统一来访主表） */
    private Long appointmentId;

    private Long checkinId;

    private String vehiclePlate;

    /** CAR/TRUCK/MOTORCYCLE/OTHER */
    private String vehicleType;

    private String vehicleBrand;

    private String vehicleColor;

    private String driverName;

    private String driverMobile;

    private Boolean parkingRequired;

    private Long parkingLocationId;

    private String parkingSpace;

    /** MANUAL/GATE_SYSTEM，空则 MANUAL */
    private String recordSource;

    private String remark;

    public Long getAppointmentId() { return appointmentId; }
    public void setAppointmentId(Long appointmentId) { this.appointmentId = appointmentId; }
    public Long getCheckinId() { return checkinId; }
    public void setCheckinId(Long checkinId) { this.checkinId = checkinId; }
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
    public Long getParkingLocationId() { return parkingLocationId; }
    public void setParkingLocationId(Long parkingLocationId) { this.parkingLocationId = parkingLocationId; }
    public String getParkingSpace() { return parkingSpace; }
    public void setParkingSpace(String parkingSpace) { this.parkingSpace = parkingSpace; }
    public String getRecordSource() { return recordSource; }
    public void setRecordSource(String recordSource) { this.recordSource = recordSource; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
