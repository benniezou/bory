package com.bory.crm.followup.domain;

import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.common.domain.CrmMainEntity;

@TableName("crm_followup_plan")
public class CrmFollowupPlan extends CrmMainEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("plan_no")
    private String planNo;

    @TableField(value = "dept_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long deptId;

    @TableField(value = "owner_employee_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long ownerEmployeeId;

    @TableField(value = "customer_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long customerId;

    @TableField(value = "contact_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long contactId;

    @TableField(value = "source_activity_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long sourceActivityId;

    @TableField(value = "plan_type", updateStrategy = FieldStrategy.ALWAYS)
    private String planType;

    @TableField(value = "plan_title", updateStrategy = FieldStrategy.ALWAYS)
    private String planTitle;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "planned_start_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime plannedStartAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "planned_end_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime plannedEndAt;

    @TableField(value = "remind_enabled", updateStrategy = FieldStrategy.ALWAYS)
    private Integer remindEnabled;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "remind_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime remindAt;

    @TableField(value = "priority", updateStrategy = FieldStrategy.ALWAYS)
    private String priority;

    @TableField(value = "plan_content", updateStrategy = FieldStrategy.ALWAYS)
    private String planContent;

    @TableField(value = "plan_status", updateStrategy = FieldStrategy.ALWAYS)
    private String planStatus;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "started_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime startedAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "completed_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime completedAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "cancelled_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime cancelledAt;

    @TableField(value = "cancel_reason", updateStrategy = FieldStrategy.ALWAYS)
    private String cancelReason;

    @TableField(value = "remarks", updateStrategy = FieldStrategy.ALWAYS)
    private String remarks;

    public String getPlanNo() { return planNo; }
    public void setPlanNo(String planNo) { this.planNo = planNo; }
    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }
    public Long getOwnerEmployeeId() { return ownerEmployeeId; }
    public void setOwnerEmployeeId(Long ownerEmployeeId) { this.ownerEmployeeId = ownerEmployeeId; }
    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public Long getContactId() { return contactId; }
    public void setContactId(Long contactId) { this.contactId = contactId; }
    public Long getSourceActivityId() { return sourceActivityId; }
    public void setSourceActivityId(Long sourceActivityId) { this.sourceActivityId = sourceActivityId; }
    public String getPlanType() { return planType; }
    public void setPlanType(String planType) { this.planType = planType; }
    public String getPlanTitle() { return planTitle; }
    public void setPlanTitle(String planTitle) { this.planTitle = planTitle; }
    public LocalDateTime getPlannedStartAt() { return plannedStartAt; }
    public void setPlannedStartAt(LocalDateTime plannedStartAt) { this.plannedStartAt = plannedStartAt; }
    public LocalDateTime getPlannedEndAt() { return plannedEndAt; }
    public void setPlannedEndAt(LocalDateTime plannedEndAt) { this.plannedEndAt = plannedEndAt; }
    public Integer getRemindEnabled() { return remindEnabled; }
    public void setRemindEnabled(Integer remindEnabled) { this.remindEnabled = remindEnabled; }
    public LocalDateTime getRemindAt() { return remindAt; }
    public void setRemindAt(LocalDateTime remindAt) { this.remindAt = remindAt; }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
    public String getPlanContent() { return planContent; }
    public void setPlanContent(String planContent) { this.planContent = planContent; }
    public String getPlanStatus() { return planStatus; }
    public void setPlanStatus(String planStatus) { this.planStatus = planStatus; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public LocalDateTime getCancelledAt() { return cancelledAt; }
    public void setCancelledAt(LocalDateTime cancelledAt) { this.cancelledAt = cancelledAt; }
    public String getCancelReason() { return cancelReason; }
    public void setCancelReason(String cancelReason) { this.cancelReason = cancelReason; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
}
