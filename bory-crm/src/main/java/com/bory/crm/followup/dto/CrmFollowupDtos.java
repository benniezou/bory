package com.bory.crm.followup.dto;

import java.time.LocalDateTime;
import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * CRM-02 客户跟进请求与查询对象。
 */
public final class CrmFollowupDtos
{
    private CrmFollowupDtos()
    {
    }

    public static class PlanQuery extends BaseEntity
    {
        private static final long serialVersionUID = 1L;

        private String keyword;
        private String planNo;
        private String planTitle;
        private Long customerId;
        private Long contactId;
        private Long ownerEmployeeId;
        private String planType;
        private String priority;
        private String planStatus;
        private Long sourceActivityId;
        private Integer overdue;

        @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime plannedStartFrom;

        @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime plannedStartTo;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public String getPlanNo() { return planNo; }
        public void setPlanNo(String planNo) { this.planNo = planNo; }
        public String getPlanTitle() { return planTitle; }
        public void setPlanTitle(String planTitle) { this.planTitle = planTitle; }
        public Long getCustomerId() { return customerId; }
        public void setCustomerId(Long customerId) { this.customerId = customerId; }
        public Long getContactId() { return contactId; }
        public void setContactId(Long contactId) { this.contactId = contactId; }
        public Long getOwnerEmployeeId() { return ownerEmployeeId; }
        public void setOwnerEmployeeId(Long ownerEmployeeId) { this.ownerEmployeeId = ownerEmployeeId; }
        public String getPlanType() { return planType; }
        public void setPlanType(String planType) { this.planType = planType; }
        public String getPriority() { return priority; }
        public void setPriority(String priority) { this.priority = priority; }
        public String getPlanStatus() { return planStatus; }
        public void setPlanStatus(String planStatus) { this.planStatus = planStatus; }
        public Long getSourceActivityId() { return sourceActivityId; }
        public void setSourceActivityId(Long sourceActivityId) { this.sourceActivityId = sourceActivityId; }
        public Integer getOverdue() { return overdue; }
        public void setOverdue(Integer overdue) { this.overdue = overdue; }
        public LocalDateTime getPlannedStartFrom() { return plannedStartFrom; }
        public void setPlannedStartFrom(LocalDateTime plannedStartFrom) { this.plannedStartFrom = plannedStartFrom; }
        public LocalDateTime getPlannedStartTo() { return plannedStartTo; }
        public void setPlannedStartTo(LocalDateTime plannedStartTo) { this.plannedStartTo = plannedStartTo; }
    }

    public static class ActivityQuery extends BaseEntity
    {
        private static final long serialVersionUID = 1L;

        private String keyword;
        private String activityNo;
        private String subject;
        private Long customerId;
        private Long followupPlanId;
        private Long contactId;
        private Long ownerEmployeeId;
        private String activityType;
        private String activityDirection;
        private String activityStatus;

        @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime activityStartFrom;

        @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime activityStartTo;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public String getActivityNo() { return activityNo; }
        public void setActivityNo(String activityNo) { this.activityNo = activityNo; }
        public String getSubject() { return subject; }
        public void setSubject(String subject) { this.subject = subject; }
        public Long getCustomerId() { return customerId; }
        public void setCustomerId(Long customerId) { this.customerId = customerId; }
        public Long getFollowupPlanId() { return followupPlanId; }
        public void setFollowupPlanId(Long followupPlanId) { this.followupPlanId = followupPlanId; }
        public Long getContactId() { return contactId; }
        public void setContactId(Long contactId) { this.contactId = contactId; }
        public Long getOwnerEmployeeId() { return ownerEmployeeId; }
        public void setOwnerEmployeeId(Long ownerEmployeeId) { this.ownerEmployeeId = ownerEmployeeId; }
        public String getActivityType() { return activityType; }
        public void setActivityType(String activityType) { this.activityType = activityType; }
        public String getActivityDirection() { return activityDirection; }
        public void setActivityDirection(String activityDirection) { this.activityDirection = activityDirection; }
        public String getActivityStatus() { return activityStatus; }
        public void setActivityStatus(String activityStatus) { this.activityStatus = activityStatus; }
        public LocalDateTime getActivityStartFrom() { return activityStartFrom; }
        public void setActivityStartFrom(LocalDateTime activityStartFrom) { this.activityStartFrom = activityStartFrom; }
        public LocalDateTime getActivityStartTo() { return activityStartTo; }
        public void setActivityStartTo(LocalDateTime activityStartTo) { this.activityStartTo = activityStartTo; }
    }

    public record PlanSaveRequest(
            @NotNull(message = "客户不能为空") Long customerId,
            Long contactId,
            @NotNull(message = "计划负责人不能为空") Long ownerEmployeeId,
            Long deptId,
            Long sourceActivityId,
            @NotBlank(message = "计划类型不能为空") @Size(max = 24) String planType,
            @NotBlank(message = "计划标题不能为空") @Size(max = 200, message = "计划标题不能超过200个字符") String planTitle,
            @NotNull(message = "计划开始时间不能为空")
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime plannedStartAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime plannedEndAt,
            Integer remindEnabled,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime remindAt,
            @Size(max = 16) String priority,
            String planContent,
            @Size(max = 1000, message = "备注不能超过1000个字符") String remarks,
            Integer version)
    {
    }

    public record PlanCompleteRequest(Long activityId, @Valid ActivitySaveRequest activity)
    {
    }

    public record PlanCancelRequest(
            @NotBlank(message = "取消原因不能为空")
            @Size(max = 500, message = "取消原因不能超过500个字符") String cancelReason)
    {
    }

    public record ActivitySaveRequest(
            @NotNull(message = "客户不能为空") Long customerId,
            Long followupPlanId,
            Long ownerEmployeeId,
            Long deptId,
            @NotBlank(message = "活动类型不能为空") @Size(max = 24) String activityType,
            @Size(max = 16) String activityDirection,
            @NotBlank(message = "活动主题不能为空") @Size(max = 200, message = "活动主题不能超过200个字符") String subject,
            @NotNull(message = "活动开始时间不能为空")
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime activityStartAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime activityEndAt,
            Integer durationMinutes,
            @Size(max = 255, message = "活动地点不能超过255个字符") String activityLocation,
            @NotBlank(message = "活动内容不能为空") String activityContent,
            String activityResult,
            @Size(max = 500, message = "后续行动不能超过500个字符") String nextAction,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime nextFollowupAt,
            List<@Valid ActivityContactInput> contacts,
            List<@Valid ActivityEmployeeInput> employees,
            Integer version)
    {
    }

    public record ActivityContactInput(
            @NotNull(message = "参与联系人不能为空") Long contactId,
            @Size(max = 24) String participantRole,
            Integer isPrimary)
    {
    }

    public record ActivityEmployeeInput(
            @NotNull(message = "参与员工不能为空") Long employeeId,
            @Size(max = 24) String participantRole)
    {
    }

    public record VoidRequest(
            @NotBlank(message = "作废原因不能为空")
            @Size(max = 500, message = "作废原因不能超过500个字符") String voidReason)
    {
    }
}
