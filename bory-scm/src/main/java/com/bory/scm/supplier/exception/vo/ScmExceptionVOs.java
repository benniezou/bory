package com.bory.scm.supplier.exception.vo;

import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.scm.supplier.exception.domain.ScmException;
import com.bory.scm.supplier.exception.domain.ScmExceptionAction;
import com.bory.scm.supplier.exception.domain.ScmExceptionAssignment;
import com.bory.scm.supplier.exception.domain.ScmExceptionEscalation;
import com.bory.scm.supplier.exception.domain.ScmExceptionRelation;
import com.bory.scm.supplier.exception.domain.ScmExceptionRule;
import com.bory.scm.supplier.exception.domain.ScmNotification;

public final class ScmExceptionVOs
{
    private ScmExceptionVOs()
    {
    }

    public record RuleVO(Long id, String ruleCode, String ruleName, Integer versionNo,
            String exceptionType, String triggerEventCode, String severity,
            Integer responseDeadlineMinutes, Integer escalationEnabled, String escalationRule,
            String notificationTemplateCode, String ruleStatus,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expireAt, Long createdBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static RuleVO from(ScmExceptionRule rule)
        {
            return new RuleVO(rule.getId(), rule.getRuleCode(), rule.getRuleName(),
                    rule.getVersionNo(), rule.getExceptionType(), rule.getTriggerEventCode(),
                    rule.getSeverity(), rule.getResponseDeadlineMinutes(),
                    rule.getEscalationEnabled(), rule.getEscalationRule(),
                    rule.getNotificationTemplateCode(), rule.getRuleStatus(),
                    rule.getEffectiveAt(), rule.getExpireAt(), rule.getCreatedBy(),
                    rule.getCreatedAt());
        }
    }

    public record ExceptionVO(Long id, String exceptionCode, Long ruleId, Integer ruleVersionNo,
            String sourceSystem, String sourceEventId, String sourceEventVersion,
            String exceptionType, String severity, Long supplierId, String businessType,
            String businessId, String exceptionTitle, String exceptionDescription,
            String exceptionStatus,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime occurredAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime detectedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime responseDeadlineAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime closedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static ExceptionVO from(ScmException exception)
        {
            return new ExceptionVO(exception.getId(), exception.getExceptionCode(),
                    exception.getRuleId(), exception.getRuleVersionNo(),
                    exception.getSourceSystem(), exception.getSourceEventId(),
                    exception.getSourceEventVersion(), exception.getExceptionType(),
                    exception.getSeverity(), exception.getSupplierId(),
                    exception.getBusinessType(), exception.getBusinessId(),
                    exception.getExceptionTitle(), exception.getExceptionDescription(),
                    exception.getExceptionStatus(), exception.getOccurredAt(),
                    exception.getDetectedAt(), exception.getResponseDeadlineAt(),
                    exception.getClosedAt(), exception.getCreatedAt());
        }
    }

    public record AssignmentVO(Long id, Long exceptionId, Integer assignmentRound,
            String assigneeType, String assigneeId, String assignmentRole, Long assignedBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime assignedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime acceptedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime completedAt,
            String assignmentStatus, String remark)
    {
        public static AssignmentVO from(ScmExceptionAssignment row)
        {
            return new AssignmentVO(row.getId(), row.getExceptionId(), row.getAssignmentRound(),
                    row.getAssigneeType(), row.getAssigneeId(), row.getAssignmentRole(),
                    row.getAssignedBy(), row.getAssignedAt(), row.getAcceptedAt(),
                    row.getCompletedAt(), row.getAssignmentStatus(), row.getRemark());
        }
    }

    public record ActionVO(Long id, Long exceptionId, Integer actionNo, String actionType,
            String actionTitle, String actionDescription, String operatorType, String operatorId,
            String actionResult, Long evidenceFileId,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime occurredAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static ActionVO from(ScmExceptionAction row)
        {
            return new ActionVO(row.getId(), row.getExceptionId(), row.getActionNo(),
                    row.getActionType(), row.getActionTitle(), row.getActionDescription(),
                    row.getOperatorType(), row.getOperatorId(), row.getActionResult(),
                    row.getEvidenceFileId(), row.getOccurredAt(), row.getCreatedAt());
        }
    }

    public record EscalationVO(Long id, Long exceptionId, Integer escalationRound,
            String previousSeverity, String newSeverity, String escalationReason,
            String escalationType, Long escalatedBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime escalatedAt,
            String notificationStatus,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static EscalationVO from(ScmExceptionEscalation row)
        {
            return new EscalationVO(row.getId(), row.getExceptionId(), row.getEscalationRound(),
                    row.getPreviousSeverity(), row.getNewSeverity(), row.getEscalationReason(),
                    row.getEscalationType(), row.getEscalatedBy(), row.getEscalatedAt(),
                    row.getNotificationStatus(), row.getCreatedAt());
        }
    }

    public record RelationVO(Long id, Long exceptionId, Long relatedExceptionId,
            String relationType, Long createdBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt, String remark)
    {
        public static RelationVO from(ScmExceptionRelation row)
        {
            return new RelationVO(row.getId(), row.getExceptionId(), row.getRelatedExceptionId(),
                    row.getRelationType(), row.getCreatedBy(), row.getCreatedAt(),
                    row.getRemark());
        }
    }

    public record NotificationVO(Long id, String notificationCode, String notificationType,
            String businessType, String businessId, Long supplierId, String title, String content,
            String templateCode, String priority, String notificationStatus,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime scheduledAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static NotificationVO from(ScmNotification row)
        {
            return new NotificationVO(row.getId(), row.getNotificationCode(),
                    row.getNotificationType(), row.getBusinessType(), row.getBusinessId(),
                    row.getSupplierId(), row.getTitle(), row.getContent(), row.getTemplateCode(),
                    row.getPriority(), row.getNotificationStatus(), row.getScheduledAt(),
                    row.getCreatedAt());
        }
    }

    public record ExceptionDetailVO(ExceptionVO exception, List<AssignmentVO> assignments,
            List<ActionVO> actions, List<EscalationVO> escalations,
            List<RelationVO> relations)
    {
    }
}
