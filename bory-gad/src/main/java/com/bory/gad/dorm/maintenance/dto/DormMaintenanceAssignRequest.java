package com.bory.gad.dorm.maintenance.dto;

/** 宿舍维修单指派请求（REPORTED/ASSIGNED 可用，ASSIGNED 可重新指派）。 */
public class DormMaintenanceAssignRequest {

    private Long assignedTo;
    private Long serviceProviderId;
    private String reason;

    public Long getAssignedTo() { return assignedTo; }
    public void setAssignedTo(Long assignedTo) { this.assignedTo = assignedTo; }
    public Long getServiceProviderId() { return serviceProviderId; }
    public void setServiceProviderId(Long serviceProviderId) { this.serviceProviderId = serviceProviderId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
