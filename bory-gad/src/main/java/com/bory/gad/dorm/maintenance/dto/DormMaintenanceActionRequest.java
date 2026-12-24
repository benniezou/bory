package com.bory.gad.dorm.maintenance.dto;

/** 宿舍维修单取消请求。 */
public class DormMaintenanceActionRequest {

    private String reason;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
