package com.bory.gad.dorm.daily.dto;

import java.time.LocalDateTime;

/** 宿舍访客离开登记请求（ARRIVED → LEFT）。 */
public class DormVisitorLeaveRequest {

    private Long companyId;
    private LocalDateTime actualLeaveAt;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public LocalDateTime getActualLeaveAt() { return actualLeaveAt; }
    public void setActualLeaveAt(LocalDateTime actualLeaveAt) { this.actualLeaveAt = actualLeaveAt; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
