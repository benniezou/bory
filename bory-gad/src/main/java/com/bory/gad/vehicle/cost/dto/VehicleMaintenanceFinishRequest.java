package com.bory.gad.vehicle.cost.dto;

import java.time.LocalDateTime;

/** 维修保养完工请求（可选，actualEndAt 缺省取当前时间）。 */
public class VehicleMaintenanceFinishRequest {

    private LocalDateTime actualEndAt;

    private String reason;

    public LocalDateTime getActualEndAt() { return actualEndAt; }
    public void setActualEndAt(LocalDateTime actualEndAt) { this.actualEndAt = actualEndAt; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
