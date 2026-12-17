package com.bory.gad.vehicle.operation.dto;

/** 车辆任务指派请求（车辆必填，驾驶员可选）。 */
public class VehicleTaskAssignRequest {

    private Long vehicleId;

    private Long driverId;

    public Long getVehicleId() { return vehicleId; }
    public void setVehicleId(Long vehicleId) { this.vehicleId = vehicleId; }
    public Long getDriverId() { return driverId; }
    public void setDriverId(Long driverId) { this.driverId = driverId; }
}
