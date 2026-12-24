package com.bory.scm.supplier.exception.domain;

import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

@TableName("scm_exception_rule")
public class ScmExceptionRule implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private String ruleCode;
    private String ruleName;
    private Integer versionNo;
    private String exceptionType;
    private String triggerEventCode;
    private String severity;
    private Integer responseDeadlineMinutes;
    private Integer escalationEnabled;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String escalationRule;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String notificationTemplateCode;
    private String ruleStatus;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime effectiveAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime expireAt;
    private Long createdBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getRuleCode() { return ruleCode; }
    public void setRuleCode(String ruleCode) { this.ruleCode = ruleCode; }
    public String getRuleName() { return ruleName; }
    public void setRuleName(String ruleName) { this.ruleName = ruleName; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public String getExceptionType() { return exceptionType; }
    public void setExceptionType(String exceptionType) { this.exceptionType = exceptionType; }
    public String getTriggerEventCode() { return triggerEventCode; }
    public void setTriggerEventCode(String triggerEventCode) { this.triggerEventCode = triggerEventCode; }
    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }
    public Integer getResponseDeadlineMinutes() { return responseDeadlineMinutes; }
    public void setResponseDeadlineMinutes(Integer responseDeadlineMinutes) { this.responseDeadlineMinutes = responseDeadlineMinutes; }
    public Integer getEscalationEnabled() { return escalationEnabled; }
    public void setEscalationEnabled(Integer escalationEnabled) { this.escalationEnabled = escalationEnabled; }
    public String getEscalationRule() { return escalationRule; }
    public void setEscalationRule(String escalationRule) { this.escalationRule = escalationRule; }
    public String getNotificationTemplateCode() { return notificationTemplateCode; }
    public void setNotificationTemplateCode(String notificationTemplateCode) { this.notificationTemplateCode = notificationTemplateCode; }
    public String getRuleStatus() { return ruleStatus; }
    public void setRuleStatus(String ruleStatus) { this.ruleStatus = ruleStatus; }
    public LocalDateTime getEffectiveAt() { return effectiveAt; }
    public void setEffectiveAt(LocalDateTime effectiveAt) { this.effectiveAt = effectiveAt; }
    public LocalDateTime getExpireAt() { return expireAt; }
    public void setExpireAt(LocalDateTime expireAt) { this.expireAt = expireAt; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
