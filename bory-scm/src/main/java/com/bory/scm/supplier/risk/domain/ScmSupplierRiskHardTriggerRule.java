package com.bory.scm.supplier.risk.domain;

import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * SCM 风险硬触发规则（表 scm_supplier_risk_hard_trigger_rule）。
 */
@TableName("scm_supplier_risk_hard_trigger_rule")
public class ScmSupplierRiskHardTriggerRule implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private String triggerCode;
    private String triggerName;
    private String targetType;
    private String eventType;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String triggerCondition;
    private String triggeredLevel;
    private String actionCode;
    private Integer emergencyFlag;
    private Integer approvalRequired;
    private String ruleStatus;
    private Integer versionNo;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTriggerCode() { return triggerCode; }
    public void setTriggerCode(String triggerCode) { this.triggerCode = triggerCode; }
    public String getTriggerName() { return triggerName; }
    public void setTriggerName(String triggerName) { this.triggerName = triggerName; }
    public String getTargetType() { return targetType; }
    public void setTargetType(String targetType) { this.targetType = targetType; }
    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }
    public String getTriggerCondition() { return triggerCondition; }
    public void setTriggerCondition(String triggerCondition) { this.triggerCondition = triggerCondition; }
    public String getTriggeredLevel() { return triggeredLevel; }
    public void setTriggeredLevel(String triggeredLevel) { this.triggeredLevel = triggeredLevel; }
    public String getActionCode() { return actionCode; }
    public void setActionCode(String actionCode) { this.actionCode = actionCode; }
    public Integer getEmergencyFlag() { return emergencyFlag; }
    public void setEmergencyFlag(Integer emergencyFlag) { this.emergencyFlag = emergencyFlag; }
    public Integer getApprovalRequired() { return approvalRequired; }
    public void setApprovalRequired(Integer approvalRequired) { this.approvalRequired = approvalRequired; }
    public String getRuleStatus() { return ruleStatus; }
    public void setRuleStatus(String ruleStatus) { this.ruleStatus = ruleStatus; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
