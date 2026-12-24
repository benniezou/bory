package com.bory.scm.supplier.governance.dto;

import java.time.LocalDateTime;
import java.util.List;

public final class ScmDataGovernanceDtos
{
    private ScmDataGovernanceDtos()
    {
    }

    public static class DataScopeRuleQuery
    {
        private String ruleCode;
        private String ruleName;
        private String businessDomain;
        private String resourceType;
        private String scopeMode;
        private String ruleStatus;

        public String getRuleCode() { return ruleCode; }
        public void setRuleCode(String ruleCode) { this.ruleCode = ruleCode; }
        public String getRuleName() { return ruleName; }
        public void setRuleName(String ruleName) { this.ruleName = ruleName; }
        public String getBusinessDomain() { return businessDomain; }
        public void setBusinessDomain(String businessDomain) { this.businessDomain = businessDomain; }
        public String getResourceType() { return resourceType; }
        public void setResourceType(String resourceType) { this.resourceType = resourceType; }
        public String getScopeMode() { return scopeMode; }
        public void setScopeMode(String scopeMode) { this.scopeMode = scopeMode; }
        public String getRuleStatus() { return ruleStatus; }
        public void setRuleStatus(String ruleStatus) { this.ruleStatus = ruleStatus; }
    }

    public record DataScopeRuleItemInput(String scopeType, String scopeValue, String includeExclude,
            Integer priority)
    {
    }

    public record DataScopeRuleCreateRequest(String ruleCode, String ruleName, String businessDomain,
            String resourceType, String scopeMode, LocalDateTime effectiveAt,
            LocalDateTime expireAt, String description, List<DataScopeRuleItemInput> items)
    {
    }

    public record DataScopeAssignmentCreateRequest(Long ruleId, String principalType,
            String principalId, LocalDateTime effectiveAt, LocalDateTime expireAt, String remark)
    {
    }

    public static class ReconciliationTaskQuery
    {
        private String taskCode;
        private String taskName;
        private String reconciliationType;
        private String taskStatus;
        private String sourceSystem;
        private String targetSystem;

        public String getTaskCode() { return taskCode; }
        public void setTaskCode(String taskCode) { this.taskCode = taskCode; }
        public String getTaskName() { return taskName; }
        public void setTaskName(String taskName) { this.taskName = taskName; }
        public String getReconciliationType() { return reconciliationType; }
        public void setReconciliationType(String reconciliationType) { this.reconciliationType = reconciliationType; }
        public String getTaskStatus() { return taskStatus; }
        public void setTaskStatus(String taskStatus) { this.taskStatus = taskStatus; }
        public String getSourceSystem() { return sourceSystem; }
        public void setSourceSystem(String sourceSystem) { this.sourceSystem = sourceSystem; }
        public String getTargetSystem() { return targetSystem; }
        public void setTargetSystem(String targetSystem) { this.targetSystem = targetSystem; }
    }

    public record ReconciliationTaskCreateRequest(String taskName, String reconciliationType,
            String sourceSystem, String targetSystem, String businessDomain,
            String executionMode, String scheduleExpression, String comparisonRule,
            Integer ruleVersion, LocalDateTime nextExecutionAt)
    {
    }

    public record ReconciliationDetailInput(String detailKey, String businessType,
            String businessId, String sourceReferenceId, String targetReferenceId,
            String comparisonStatus, String sourceDigest, String targetDigest,
            String differenceSummary)
    {
    }

    public record ReconciliationExecutionRequest(List<ReconciliationDetailInput> details)
    {
    }

    public record ReconciliationResolutionRequest(String resolutionType, String resolutionRemark)
    {
    }

    public static class ReconciliationDetailQuery
    {
        private Long taskId;
        private Integer executionNo;
        private String comparisonStatus;
        private String processingStatus;
        private String businessType;
        private String businessId;

        public Long getTaskId() { return taskId; }
        public void setTaskId(Long taskId) { this.taskId = taskId; }
        public Integer getExecutionNo() { return executionNo; }
        public void setExecutionNo(Integer executionNo) { this.executionNo = executionNo; }
        public String getComparisonStatus() { return comparisonStatus; }
        public void setComparisonStatus(String comparisonStatus) { this.comparisonStatus = comparisonStatus; }
        public String getProcessingStatus() { return processingStatus; }
        public void setProcessingStatus(String processingStatus) { this.processingStatus = processingStatus; }
        public String getBusinessType() { return businessType; }
        public void setBusinessType(String businessType) { this.businessType = businessType; }
        public String getBusinessId() { return businessId; }
        public void setBusinessId(String businessId) { this.businessId = businessId; }
    }

    public record StateTransitionRequest(String aggregateType, Long aggregateId,
            String previousStatus, String newStatus, String transitionEvent, String operatorType,
            String operatorId, String transitionReason, String sourceSystem,
            String sourceEventId, LocalDateTime occurredAt)
    {
    }

    public static class StateTransitionLogQuery
    {
        private String aggregateType;
        private Long aggregateId;
        private String operatorId;
        private String newStatus;

        public String getAggregateType() { return aggregateType; }
        public void setAggregateType(String aggregateType) { this.aggregateType = aggregateType; }
        public Long getAggregateId() { return aggregateId; }
        public void setAggregateId(Long aggregateId) { this.aggregateId = aggregateId; }
        public String getOperatorId() { return operatorId; }
        public void setOperatorId(String operatorId) { this.operatorId = operatorId; }
        public String getNewStatus() { return newStatus; }
        public void setNewStatus(String newStatus) { this.newStatus = newStatus; }
    }

    public record RetentionPolicyCreateRequest(String policyCode, String policyName,
            String businessDomain, String resourceType, String retentionType,
            Integer retentionDays, Integer archiveEnabled, Integer deleteEnabled,
            Integer legalHoldEnabled, LocalDateTime effectiveAt, LocalDateTime expireAt,
            String description)
    {
    }

    public static class RetentionPolicyQuery
    {
        private String policyCode;
        private String businessDomain;
        private String resourceType;
        private String policyStatus;

        public String getPolicyCode() { return policyCode; }
        public void setPolicyCode(String policyCode) { this.policyCode = policyCode; }
        public String getBusinessDomain() { return businessDomain; }
        public void setBusinessDomain(String businessDomain) { this.businessDomain = businessDomain; }
        public String getResourceType() { return resourceType; }
        public void setResourceType(String resourceType) { this.resourceType = resourceType; }
        public String getPolicyStatus() { return policyStatus; }
        public void setPolicyStatus(String policyStatus) { this.policyStatus = policyStatus; }
    }
}
