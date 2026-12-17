package com.bory.gad.dorm.residence.dto;

import java.time.LocalDateTime;

public class DormAllocationActionRequest {
    private Long companyId;
    private String reason;
    private LocalDateTime actualTime;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public LocalDateTime getActualTime() { return actualTime; }
    public void setActualTime(LocalDateTime actualTime) { this.actualTime = actualTime; }
}
