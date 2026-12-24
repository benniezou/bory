package com.bory.scm.supplier.governance.vo;

import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.scm.supplier.governance.domain.ScmDataRetentionPolicy;
import com.bory.scm.supplier.governance.domain.ScmDataScopeAssignment;
import com.bory.scm.supplier.governance.domain.ScmDataScopeRule;
import com.bory.scm.supplier.governance.domain.ScmDataScopeRuleItem;
import com.bory.scm.supplier.governance.domain.ScmReconciliationDetail;
import com.bory.scm.supplier.governance.domain.ScmReconciliationTask;
import com.bory.scm.supplier.governance.domain.ScmStateTransitionLog;

public final class ScmDataGovernanceVOs
{
    private ScmDataGovernanceVOs()
    {
    }

    public record DataScopeRuleItemVO(Long id, Long ruleId, String scopeType, String scopeValue,
            String includeExclude, Integer priority,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static DataScopeRuleItemVO from(ScmDataScopeRuleItem item)
        {
            return new DataScopeRuleItemVO(item.getId(), item.getRuleId(), item.getScopeType(),
                    item.getScopeValue(), item.getIncludeExclude(), item.getPriority(),
                    item.getCreatedAt());
        }
    }

    public record DataScopeRuleVO(Long id, String ruleCode, String ruleName, String businessDomain,
            String resourceType, String scopeMode, String ruleStatus, Integer ruleVersion,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expireAt,
            String description, Long createdBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt,
            List<DataScopeRuleItemVO> items)
    {
        public static DataScopeRuleVO from(ScmDataScopeRule rule, List<DataScopeRuleItemVO> items)
        {
            return new DataScopeRuleVO(rule.getId(), rule.getRuleCode(), rule.getRuleName(),
                    rule.getBusinessDomain(), rule.getResourceType(), rule.getScopeMode(),
                    rule.getRuleStatus(), rule.getRuleVersion(), rule.getEffectiveAt(),
                    rule.getExpireAt(), rule.getDescription(), rule.getCreatedBy(),
                    rule.getCreatedAt(), items);
        }
    }

    public record DataScopeAssignmentVO(Long id, Long ruleId, String principalType,
            String principalId, String assignmentStatus,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expireAt,
            Long assignedBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime assignedAt,
            Long revokedBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime revokedAt, String remark)
    {
        public static DataScopeAssignmentVO from(ScmDataScopeAssignment assignment)
        {
            return new DataScopeAssignmentVO(assignment.getId(), assignment.getRuleId(),
                    assignment.getPrincipalType(), assignment.getPrincipalId(),
                    assignment.getAssignmentStatus(), assignment.getEffectiveAt(),
                    assignment.getExpireAt(), assignment.getAssignedBy(),
                    assignment.getAssignedAt(), assignment.getRevokedBy(),
                    assignment.getRevokedAt(), assignment.getRemark());
        }
    }

    public record ReconciliationTaskVO(Long id, String taskCode, String taskName,
            String reconciliationType, String sourceSystem, String targetSystem,
            String businessDomain, String executionMode, String scheduleExpression,
            String comparisonRule, Integer ruleVersion, String taskStatus,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime lastExecutionAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime nextExecutionAt,
            Long createdBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updatedAt)
    {
        public static ReconciliationTaskVO from(ScmReconciliationTask task)
        {
            return new ReconciliationTaskVO(task.getId(), task.getTaskCode(), task.getTaskName(),
                    task.getReconciliationType(), task.getSourceSystem(), task.getTargetSystem(),
                    task.getBusinessDomain(), task.getExecutionMode(), task.getScheduleExpression(),
                    task.getComparisonRule(), task.getRuleVersion(), task.getTaskStatus(),
                    task.getLastExecutionAt(), task.getNextExecutionAt(), task.getCreatedBy(),
                    task.getCreatedAt(), task.getUpdatedAt());
        }
    }

    public record ReconciliationDetailVO(Long id, Long taskId, Integer executionNo,
            String detailKey, String businessType, String businessId, String sourceSystem,
            String sourceReferenceId, String targetSystem, String targetReferenceId,
            String comparisonStatus, String sourceDigest, String targetDigest,
            String differenceSummary, String processingStatus, String resolutionType,
            String resolutionRemark, Long resolvedBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime resolvedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static ReconciliationDetailVO from(ScmReconciliationDetail detail)
        {
            return new ReconciliationDetailVO(detail.getId(), detail.getTaskId(),
                    detail.getExecutionNo(), detail.getDetailKey(), detail.getBusinessType(),
                    detail.getBusinessId(), detail.getSourceSystem(),
                    detail.getSourceReferenceId(), detail.getTargetSystem(),
                    detail.getTargetReferenceId(), detail.getComparisonStatus(),
                    detail.getSourceDigest(), detail.getTargetDigest(),
                    detail.getDifferenceSummary(), detail.getProcessingStatus(),
                    detail.getResolutionType(), detail.getResolutionRemark(),
                    detail.getResolvedBy(), detail.getResolvedAt(), detail.getCreatedAt());
        }
    }

    public record ReconciliationExecutionVO(Long taskId, Integer executionNo,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime executedAt,
            Integer totalCount, Integer discrepancyCount, List<ReconciliationDetailVO> details)
    {
    }

    public record StateTransitionLogVO(Long id, String aggregateType, Long aggregateId,
            Integer transitionNo, String previousStatus, String newStatus,
            String transitionEvent, String operatorType, String operatorId,
            String transitionReason, String sourceSystem, String sourceEventId,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime occurredAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static StateTransitionLogVO from(ScmStateTransitionLog log)
        {
            return new StateTransitionLogVO(log.getId(), log.getAggregateType(),
                    log.getAggregateId(), log.getTransitionNo(), log.getPreviousStatus(),
                    log.getNewStatus(), log.getTransitionEvent(), log.getOperatorType(),
                    log.getOperatorId(), log.getTransitionReason(), log.getSourceSystem(),
                    log.getSourceEventId(), log.getOccurredAt(), log.getCreatedAt());
        }
    }

    public record RetentionPolicyVO(Long id, String policyCode, String policyName,
            String businessDomain, String resourceType, String retentionType,
            Integer retentionDays, Integer archiveEnabled, Integer deleteEnabled,
            Integer legalHoldEnabled, Integer policyVersion, String policyStatus,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expireAt,
            String description, Long createdBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static RetentionPolicyVO from(ScmDataRetentionPolicy policy)
        {
            return new RetentionPolicyVO(policy.getId(), policy.getPolicyCode(),
                    policy.getPolicyName(), policy.getBusinessDomain(), policy.getResourceType(),
                    policy.getRetentionType(), policy.getRetentionDays(),
                    policy.getArchiveEnabled(), policy.getDeleteEnabled(),
                    policy.getLegalHoldEnabled(), policy.getPolicyVersion(),
                    policy.getPolicyStatus(), policy.getEffectiveAt(), policy.getExpireAt(),
                    policy.getDescription(), policy.getCreatedBy(), policy.getCreatedAt());
        }
    }
}
