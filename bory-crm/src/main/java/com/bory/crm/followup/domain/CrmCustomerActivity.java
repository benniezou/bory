package com.bory.crm.followup.domain;

import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.common.domain.CrmMainEntity;

@TableName("crm_customer_activity")
public class CrmCustomerActivity extends CrmMainEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("activity_no")
    private String activityNo;

    @TableField(value = "dept_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long deptId;

    @TableField(value = "owner_employee_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long ownerEmployeeId;

    @TableField(value = "customer_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long customerId;

    @TableField(value = "followup_plan_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long followupPlanId;

    @TableField(value = "activity_type", updateStrategy = FieldStrategy.ALWAYS)
    private String activityType;

    @TableField(value = "activity_direction", updateStrategy = FieldStrategy.ALWAYS)
    private String activityDirection;

    @TableField(value = "subject", updateStrategy = FieldStrategy.ALWAYS)
    private String subject;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "activity_start_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime activityStartAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "activity_end_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime activityEndAt;

    @TableField(value = "duration_minutes", updateStrategy = FieldStrategy.ALWAYS)
    private Integer durationMinutes;

    @TableField(value = "activity_location", updateStrategy = FieldStrategy.ALWAYS)
    private String activityLocation;

    @TableField(value = "activity_content", updateStrategy = FieldStrategy.ALWAYS)
    private String activityContent;

    @TableField(value = "activity_result", updateStrategy = FieldStrategy.ALWAYS)
    private String activityResult;

    @TableField(value = "next_action", updateStrategy = FieldStrategy.ALWAYS)
    private String nextAction;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "next_followup_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime nextFollowupAt;

    @TableField(value = "activity_status", updateStrategy = FieldStrategy.ALWAYS)
    private String activityStatus;

    @TableField(value = "void_reason", updateStrategy = FieldStrategy.ALWAYS)
    private String voidReason;

    public String getActivityNo() { return activityNo; }
    public void setActivityNo(String activityNo) { this.activityNo = activityNo; }
    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }
    public Long getOwnerEmployeeId() { return ownerEmployeeId; }
    public void setOwnerEmployeeId(Long ownerEmployeeId) { this.ownerEmployeeId = ownerEmployeeId; }
    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public Long getFollowupPlanId() { return followupPlanId; }
    public void setFollowupPlanId(Long followupPlanId) { this.followupPlanId = followupPlanId; }
    public String getActivityType() { return activityType; }
    public void setActivityType(String activityType) { this.activityType = activityType; }
    public String getActivityDirection() { return activityDirection; }
    public void setActivityDirection(String activityDirection) { this.activityDirection = activityDirection; }
    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }
    public LocalDateTime getActivityStartAt() { return activityStartAt; }
    public void setActivityStartAt(LocalDateTime activityStartAt) { this.activityStartAt = activityStartAt; }
    public LocalDateTime getActivityEndAt() { return activityEndAt; }
    public void setActivityEndAt(LocalDateTime activityEndAt) { this.activityEndAt = activityEndAt; }
    public Integer getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(Integer durationMinutes) { this.durationMinutes = durationMinutes; }
    public String getActivityLocation() { return activityLocation; }
    public void setActivityLocation(String activityLocation) { this.activityLocation = activityLocation; }
    public String getActivityContent() { return activityContent; }
    public void setActivityContent(String activityContent) { this.activityContent = activityContent; }
    public String getActivityResult() { return activityResult; }
    public void setActivityResult(String activityResult) { this.activityResult = activityResult; }
    public String getNextAction() { return nextAction; }
    public void setNextAction(String nextAction) { this.nextAction = nextAction; }
    public LocalDateTime getNextFollowupAt() { return nextFollowupAt; }
    public void setNextFollowupAt(LocalDateTime nextFollowupAt) { this.nextFollowupAt = nextFollowupAt; }
    public String getActivityStatus() { return activityStatus; }
    public void setActivityStatus(String activityStatus) { this.activityStatus = activityStatus; }
    public String getVoidReason() { return voidReason; }
    public void setVoidReason(String voidReason) { this.voidReason = voidReason; }
}
