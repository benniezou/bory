package com.bory.scm.supplier.exception.dto;

import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public final class ScmExceptionDtos
{
    private ScmExceptionDtos()
    {
    }

    public static class RuleQuery
    {
        private String ruleCode;
        private String exceptionType;
        private String ruleStatus;
        private String keyword;

        public String getRuleCode() { return ruleCode; }
        public void setRuleCode(String ruleCode) { this.ruleCode = ruleCode; }
        public String getExceptionType() { return exceptionType; }
        public void setExceptionType(String exceptionType) { this.exceptionType = exceptionType; }
        public String getRuleStatus() { return ruleStatus; }
        public void setRuleStatus(String ruleStatus) { this.ruleStatus = ruleStatus; }
        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
    }

    public static class ExceptionQuery
    {
        private String exceptionType;
        private String severity;
        private String exceptionStatus;
        private Long supplierId;
        private String sourceSystem;
        private String keyword;

        public String getExceptionType() { return exceptionType; }
        public void setExceptionType(String exceptionType) { this.exceptionType = exceptionType; }
        public String getSeverity() { return severity; }
        public void setSeverity(String severity) { this.severity = severity; }
        public String getExceptionStatus() { return exceptionStatus; }
        public void setExceptionStatus(String exceptionStatus) { this.exceptionStatus = exceptionStatus; }
        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
        public String getSourceSystem() { return sourceSystem; }
        public void setSourceSystem(String sourceSystem) { this.sourceSystem = sourceSystem; }
        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
    }

    public static class NotificationQuery
    {
        private String notificationType;
        private Long supplierId;
        private String notificationStatus;
        private String keyword;

        public String getNotificationType() { return notificationType; }
        public void setNotificationType(String notificationType) { this.notificationType = notificationType; }
        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
        public String getNotificationStatus() { return notificationStatus; }
        public void setNotificationStatus(String notificationStatus) { this.notificationStatus = notificationStatus; }
        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
    }

    public record RuleCreateRequest(
            @NotBlank String ruleCode,
            @NotBlank String ruleName,
            @NotBlank String exceptionType,
            @NotBlank String triggerEventCode,
            @NotBlank String severity,
            Integer responseDeadlineMinutes,
            Integer escalationEnabled,
            String escalationRule,
            String notificationTemplateCode,
            @NotNull LocalDateTime effectiveAt,
            LocalDateTime expireAt)
    {
    }

    public record ExceptionCreateRequest(
            @NotNull Long ruleId,
            @NotBlank String sourceSystem,
            @NotBlank String sourceEventId,
            String sourceEventVersion,
            Long supplierId,
            String businessType,
            String businessId,
            @NotBlank String exceptionTitle,
            String exceptionDescription,
            @NotNull LocalDateTime occurredAt,
            LocalDateTime detectedAt)
    {
    }

    public record AssignmentCreateRequest(
            @Valid @NotEmpty List<AssignmentTarget> assignees,
            @NotBlank String assignmentRole,
            String remark)
    {
    }

    public record AssignmentTarget(
            @NotBlank String assigneeType,
            @NotBlank String assigneeId)
    {
    }

    public record ActionCreateRequest(
            @NotBlank String actionType,
            @NotBlank String actionTitle,
            String actionDescription,
            String actionResult,
            Long evidenceFileId,
            @NotNull LocalDateTime occurredAt)
    {
    }

    public record EscalationCreateRequest(
            @NotBlank String newSeverity,
            @NotBlank String escalationReason,
            @NotBlank String escalationType)
    {
    }

    public record RelationCreateRequest(
            @NotNull Long relatedExceptionId,
            @NotBlank String relationType,
            String remark)
    {
    }

    public record NotificationCreateRequest(
            @NotBlank String notificationType,
            String businessType,
            String businessId,
            Long supplierId,
            @NotBlank String title,
            String content,
            String templateCode,
            @NotBlank String priority,
            LocalDateTime scheduledAt)
    {
    }
}
