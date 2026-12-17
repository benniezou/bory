package com.bory.gad.report.subscribe.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/** GAD报表订阅（gad_report_subscription）。 */
@TableName("gad_report_subscription")
public class ReportSubscription {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("subscription_no")
    private String subscriptionNo;

    @TableField("report_id")
    private Long reportId;

    @TableField("subscriber_user_id")
    private Long subscriberUserId;

    @TableField("subscription_name")
    private String subscriptionName;

    @TableField("schedule_type")
    private String scheduleType;

    @TableField("delivery_channel")
    private String deliveryChannel;

    @TableField("export_format")
    private String exportFormat;

    @TableField("parameter_config")
    private String parameterConfig;

    @TableField("subscription_status")
    private String subscriptionStatus;

    @TableField("next_delivery_at")
    private LocalDateTime nextDeliveryAt;

    @TableField("last_delivery_at")
    private LocalDateTime lastDeliveryAt;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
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
    public String getSubscriptionStatus() { return subscriptionStatus; }
    public void setSubscriptionStatus(String subscriptionStatus) { this.subscriptionStatus = subscriptionStatus; }
    public LocalDateTime getNextDeliveryAt() { return nextDeliveryAt; }
    public void setNextDeliveryAt(LocalDateTime nextDeliveryAt) { this.nextDeliveryAt = nextDeliveryAt; }
    public LocalDateTime getLastDeliveryAt() { return lastDeliveryAt; }
    public void setLastDeliveryAt(LocalDateTime lastDeliveryAt) { this.lastDeliveryAt = lastDeliveryAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
