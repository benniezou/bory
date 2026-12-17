package com.bory.gad.report.subscribe.dto;

import java.time.LocalDateTime;

/** 报表订阅新增/修改请求（subscription_no 由系统发号，拒绝手工填写）。 */
public class ReportSubscriptionUpsertRequest {

    private Long companyId;
    /** 仅用于拒绝手工编号：非空即报错。 */
    private String subscriptionNo;
    private Long reportId;
    private Long subscriberUserId;
    private String subscriptionName;
    private String scheduleType;
    private String deliveryChannel;
    private String exportFormat;
    private String parameterConfig;
    private LocalDateTime nextDeliveryAt;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getSubscriptionNo() { return subscriptionNo; }
    public void setSubscriptionNo(String subscriptionNo) { this.subscriptionNo = subscriptionNo; }
    public Long getReportId() { return reportId; }
    public void setReportId(Long reportId) { this.reportId = reportId; }
    public Long getSubscriberUserId() { return subscriberUserId; }
    public void setSubscriberUserId(Long subscriberUserId) { this.subscriberUserId = subscriberUserId; }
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
    public LocalDateTime getNextDeliveryAt() { return nextDeliveryAt; }
    public void setNextDeliveryAt(LocalDateTime nextDeliveryAt) { this.nextDeliveryAt = nextDeliveryAt; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
