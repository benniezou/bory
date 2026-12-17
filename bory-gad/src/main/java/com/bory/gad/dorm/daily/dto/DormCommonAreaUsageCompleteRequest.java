package com.bory.gad.dorm.daily.dto;

import java.time.LocalDateTime;

/** 宿舍公共区域完成使用请求（IN_USE → COMPLETED）。 */
public class DormCommonAreaUsageCompleteRequest {

    private Long companyId;
    private LocalDateTime actualEndAt;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public LocalDateTime getActualEndAt() { return actualEndAt; }
    public void setActualEndAt(LocalDateTime actualEndAt) { this.actualEndAt = actualEndAt; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
