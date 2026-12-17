package com.bory.gad.report.subscribe.dto;

/** 报表订阅发送记录动作请求：发送/完成/失败。 */
public class ReportSubscriptionDeliveryActionRequest {

    private Long companyId;
    private String errorMessage;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
