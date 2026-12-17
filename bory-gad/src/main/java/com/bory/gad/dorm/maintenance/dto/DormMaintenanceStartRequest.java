package com.bory.gad.dorm.maintenance.dto;

import java.time.LocalDateTime;

/** 宿舍维修单开始维修请求（ASSIGNED → IN_PROGRESS）。 */
public class DormMaintenanceStartRequest {

    private Long companyId;
    private LocalDateTime actualStartAt;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public LocalDateTime getActualStartAt() { return actualStartAt; }
    public void setActualStartAt(LocalDateTime actualStartAt) { this.actualStartAt = actualStartAt; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
