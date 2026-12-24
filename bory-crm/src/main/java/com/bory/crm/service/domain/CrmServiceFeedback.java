package com.bory.crm.service.domain;

import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.common.domain.CrmAuditEntity;

/**
 * 客户服务反馈（crm_service_feedback），支持多次反馈，只追加保留历史。
 */
@TableName("crm_service_feedback")
public class CrmServiceFeedback extends CrmAuditEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("ticket_id")
    private Long ticketId;

    @TableField("feedback_no")
    private Integer feedbackNo;

    @TableField(value = "customer_confirmed", updateStrategy = FieldStrategy.ALWAYS)
    private Integer customerConfirmed;

    @TableField(value = "satisfaction_score", updateStrategy = FieldStrategy.ALWAYS)
    private Integer satisfactionScore;

    @TableField(value = "satisfaction_level", updateStrategy = FieldStrategy.ALWAYS)
    private String satisfactionLevel;

    @TableField(value = "feedback_content", updateStrategy = FieldStrategy.ALWAYS)
    private String feedbackContent;

    @TableField(value = "feedback_contact_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long feedbackContactId;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "feedback_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime feedbackAt;

    @TableField(value = "need_followup", updateStrategy = FieldStrategy.ALWAYS)
    private Integer needFollowup;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "followup_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime followupAt;

    public Long getTicketId() { return ticketId; }
    public void setTicketId(Long ticketId) { this.ticketId = ticketId; }
    public Integer getFeedbackNo() { return feedbackNo; }
    public void setFeedbackNo(Integer feedbackNo) { this.feedbackNo = feedbackNo; }
    public Integer getCustomerConfirmed() { return customerConfirmed; }
    public void setCustomerConfirmed(Integer customerConfirmed) { this.customerConfirmed = customerConfirmed; }
    public Integer getSatisfactionScore() { return satisfactionScore; }
    public void setSatisfactionScore(Integer satisfactionScore) { this.satisfactionScore = satisfactionScore; }
    public String getSatisfactionLevel() { return satisfactionLevel; }
    public void setSatisfactionLevel(String satisfactionLevel) { this.satisfactionLevel = satisfactionLevel; }
    public String getFeedbackContent() { return feedbackContent; }
    public void setFeedbackContent(String feedbackContent) { this.feedbackContent = feedbackContent; }
    public Long getFeedbackContactId() { return feedbackContactId; }
    public void setFeedbackContactId(Long feedbackContactId) { this.feedbackContactId = feedbackContactId; }
    public LocalDateTime getFeedbackAt() { return feedbackAt; }
    public void setFeedbackAt(LocalDateTime feedbackAt) { this.feedbackAt = feedbackAt; }
    public Integer getNeedFollowup() { return needFollowup; }
    public void setNeedFollowup(Integer needFollowup) { this.needFollowup = needFollowup; }
    public LocalDateTime getFollowupAt() { return followupAt; }
    public void setFollowupAt(LocalDateTime followupAt) { this.followupAt = followupAt; }
}
