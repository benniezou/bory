package com.bory.gad.dorm.daily.dto;

import java.time.LocalDateTime;

/** 宿舍公共区域开始使用请求（CONFIRMED → IN_USE）。 */
public class DormCommonAreaUsageStartRequest {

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
