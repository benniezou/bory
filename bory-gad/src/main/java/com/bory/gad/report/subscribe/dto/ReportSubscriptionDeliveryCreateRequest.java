package com.bory.gad.report.subscribe.dto;

/** 报表订阅发送记录创建请求（delivery_no 由系统发号，拒绝手工填写）。 */
public class ReportSubscriptionDeliveryCreateRequest {

    private Long companyId;
    private Long subscriptionId;
    private Long reportRunId;
    /** 仅用于拒绝手工编号：非空即报错。 */
    private String deliveryNo;
    private String deliveryChannel;
    private String recipientSnapshot;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSubscriptionId() { return subscriptionId; }
    public void setSubscriptionId(Long subscriptionId) { this.subscriptionId = subscriptionId; }
    public Long getReportRunId() { return reportRunId; }
    public void setReportRunId(Long reportRunId) { this.reportRunId = reportRunId; }
    public String getDeliveryNo() { return deliveryNo; }
    public void setDeliveryNo(String deliveryNo) { this.deliveryNo = deliveryNo; }
    public String getDeliveryChannel() { return deliveryChannel; }
    public void setDeliveryChannel(String deliveryChannel) { this.deliveryChannel = deliveryChannel; }
    public String getRecipientSnapshot() { return recipientSnapshot; }
    public void setRecipientSnapshot(String recipientSnapshot) { this.recipientSnapshot = recipientSnapshot; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
