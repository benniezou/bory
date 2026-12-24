package com.bory.gad.report.subscribe.dto;

/** 报表订阅状态变更请求。 */
public class ReportSubscriptionStatusRequest {

    private String status;
    private String reason;

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
