package com.bory.gad.dorm.daily.dto;

import java.time.LocalDateTime;

/** 宿舍访客离开登记请求（ARRIVED → LEFT）。 */
public class DormVisitorLeaveRequest {

    private LocalDateTime actualLeaveAt;
    private String reason;

    public LocalDateTime getActualLeaveAt() { return actualLeaveAt; }
    public void setActualLeaveAt(LocalDateTime actualLeaveAt) { this.actualLeaveAt = actualLeaveAt; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
