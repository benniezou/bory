package com.bory.gad.dorm.residence.dto;

import java.time.LocalDateTime;

public class DormAllocationActionRequest {
    private String reason;
    private LocalDateTime actualTime;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public LocalDateTime getActualTime() { return actualTime; }
    public void setActualTime(LocalDateTime actualTime) { this.actualTime = actualTime; }
}
