package com.bory.gad.dorm.residence.dto;

import java.time.LocalDateTime;

public class DormCheckoutActionRequest {
    private Long companyId;
    private String reason;
    private LocalDateTime actualCheckoutAt;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public LocalDateTime getActualCheckoutAt() { return actualCheckoutAt; }
    public void setActualCheckoutAt(LocalDateTime actualCheckoutAt) { this.actualCheckoutAt = actualCheckoutAt; }
}
