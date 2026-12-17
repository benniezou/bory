package com.bory.gad.vehicle.cost.dto;

import java.time.LocalDateTime;

/** 维修保养开始请求（可选，actualStartAt 缺省取当前时间）。 */
public class VehicleMaintenanceStartRequest {

    private LocalDateTime actualStartAt;

    private String reason;

    public LocalDateTime getActualStartAt() { return actualStartAt; }
    public void setActualStartAt(LocalDateTime actualStartAt) { this.actualStartAt = actualStartAt; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
