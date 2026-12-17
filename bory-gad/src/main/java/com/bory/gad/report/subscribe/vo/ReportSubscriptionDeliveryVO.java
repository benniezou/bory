package com.bory.gad.report.subscribe.vo;

/** 报表订阅发送记录视图。 */
public class ReportSubscriptionDeliveryVO {

    private String id;
    private String companyId;
    private String subscriptionId;
    private String reportRunId;
    private String deliveryNo;
    private String deliveryChannel;
    private String recipientSnapshot;
    private String deliveryStatus;
    private String errorMessage;
    private String sentAt;
    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getSubscriptionId() { return subscriptionId; }
    public void setSubscriptionId(String subscriptionId) { this.subscriptionId = subscriptionId; }
    public String getReportRunId() { return reportRunId; }
    public void setReportRunId(String reportRunId) { this.reportRunId = reportRunId; }
    public String getDeliveryNo() { return deliveryNo; }
    public void setDeliveryNo(String deliveryNo) { this.deliveryNo = deliveryNo; }
    public String getDeliveryChannel() { return deliveryChannel; }
    public void setDeliveryChannel(String deliveryChannel) { this.deliveryChannel = deliveryChannel; }
    public String getRecipientSnapshot() { return recipientSnapshot; }
    public void setRecipientSnapshot(String recipientSnapshot) { this.recipientSnapshot = recipientSnapshot; }
    public String getDeliveryStatus() { return deliveryStatus; }
    public void setDeliveryStatus(String deliveryStatus) { this.deliveryStatus = deliveryStatus; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public String getSentAt() { return sentAt; }
    public void setSentAt(String sentAt) { this.sentAt = sentAt; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
