package com.bory.gad.dorm.residence.dto;

import java.time.LocalDateTime;

public class DormCheckoutActionRequest {
    private String reason;
    private LocalDateTime actualCheckoutAt;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public LocalDateTime getActualCheckoutAt() { return actualCheckoutAt; }
    public void setActualCheckoutAt(LocalDateTime actualCheckoutAt) { this.actualCheckoutAt = actualCheckoutAt; }
}
