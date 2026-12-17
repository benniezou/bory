package com.bory.gad.dorm.maintenance.dto;

/** 宿舍维修单取消请求。 */
public class DormMaintenanceActionRequest {

    private Long companyId;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
