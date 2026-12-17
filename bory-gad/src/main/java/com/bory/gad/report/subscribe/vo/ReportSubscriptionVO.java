package com.bory.gad.report.subscribe.vo;

/** 报表订阅视图。 */
public class ReportSubscriptionVO {

    private String id;
    private String companyId;
    private String subscriptionNo;
    private String reportId;
    private String subscriberUserId;
    private String subscriptionName;
    private String scheduleType;
    private String deliveryChannel;
    private String exportFormat;
    private String parameterConfig;
    private String subscriptionStatus;
    private String nextDeliveryAt;
    private String lastDeliveryAt;
    private String createdAt;
    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getSubscriptionNo() { return subscriptionNo; }
    public void setSubscriptionNo(String subscriptionNo) { this.subscriptionNo = subscriptionNo; }
    public String getReportId() { return reportId; }
    public void setReportId(String reportId) { this.reportId = reportId; }
    public String getSubscriberUserId() { return subscriberUserId; }
    public void setSubscriberUserId(String subscriberUserId) { this.subscriberUserId = subscriberUserId; }
    public String getSubscriptionName() { return subscriptionName; }
    public void setSubscriptionName(String subscriptionName) { this.subscriptionName = subscriptionName; }
    public String getScheduleType() { return scheduleType; }
    public void setScheduleType(String scheduleType) { this.scheduleType = scheduleType; }
    public String getDeliveryChannel() { return deliveryChannel; }
    public void setDeliveryChannel(String deliveryChannel) { this.deliveryChannel = deliveryChannel; }
    public String getExportFormat() { return exportFormat; }
    public void setExportFormat(String exportFormat) { this.exportFormat = exportFormat; }
    public String getParameterConfig() { return parameterConfig; }
    public void setParameterConfig(String parameterConfig) { this.parameterConfig = parameterConfig; }
    public String getSubscriptionStatus() { return subscriptionStatus; }
    public void setSubscriptionStatus(String subscriptionStatus) { this.subscriptionStatus = subscriptionStatus; }
    public String getNextDeliveryAt() { return nextDeliveryAt; }
    public void setNextDeliveryAt(String nextDeliveryAt) { this.nextDeliveryAt = nextDeliveryAt; }
    public String getLastDeliveryAt() { return lastDeliveryAt; }
    public void setLastDeliveryAt(String lastDeliveryAt) { this.lastDeliveryAt = lastDeliveryAt; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
