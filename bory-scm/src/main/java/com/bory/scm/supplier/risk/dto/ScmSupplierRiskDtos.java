package com.bory.scm.supplier.risk.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * SCM G09 供应商风险领域请求对象。
 */
public final class ScmSupplierRiskDtos
{
    private ScmSupplierRiskDtos()
    {
    }

    public static class RuleQuery
    {
        private String keyword;
        private String assessmentScope;
        private String ruleStatus;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public String getAssessmentScope() { return assessmentScope; }
        public void setAssessmentScope(String assessmentScope) { this.assessmentScope = assessmentScope; }
        public String getRuleStatus() { return ruleStatus; }
        public void setRuleStatus(String ruleStatus) { this.ruleStatus = ruleStatus; }
    }

    public static class TriggerQuery
    {
        private String keyword;
        private String targetType;
        private String eventType;
        private String ruleStatus;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public String getTargetType() { return targetType; }
        public void setTargetType(String targetType) { this.targetType = targetType; }
        public String getEventType() { return eventType; }
        public void setEventType(String eventType) { this.eventType = eventType; }
        public String getRuleStatus() { return ruleStatus; }
        public void setRuleStatus(String ruleStatus) { this.ruleStatus = ruleStatus; }
    }

    public static class AssessmentQuery
    {
        private String keyword;
        private Long supplierId;
        private String targetType;
        private Long targetId;
        private String riskLevel;
        private String assessmentStatus;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
        public String getTargetType() { return targetType; }
        public void setTargetType(String targetType) { this.targetType = targetType; }
        public Long getTargetId() { return targetId; }
        public void setTargetId(Long targetId) { this.targetId = targetId; }
        public String getRiskLevel() { return riskLevel; }
        public void setRiskLevel(String riskLevel) { this.riskLevel = riskLevel; }
        public String getAssessmentStatus() { return assessmentStatus; }
        public void setAssessmentStatus(String assessmentStatus) { this.assessmentStatus = assessmentStatus; }
    }

    public static class EventQuery
    {
        private String keyword;
        private Long supplierId;
        private String eventType;
        private String eventStatus;
        private String eventLevel;
        private String targetType;
        private Long targetId;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
        public String getEventType() { return eventType; }
        public void setEventType(String eventType) { this.eventType = eventType; }
        public String getEventStatus() { return eventStatus; }
        public void setEventStatus(String eventStatus) { this.eventStatus = eventStatus; }
        public String getEventLevel() { return eventLevel; }
        public void setEventLevel(String eventLevel) { this.eventLevel = eventLevel; }
        public String getTargetType() { return targetType; }
        public void setTargetType(String targetType) { this.targetType = targetType; }
        public Long getTargetId() { return targetId; }
        public void setTargetId(Long targetId) { this.targetId = targetId; }
    }

    public static class SuspensionQuery
    {
        private String keyword;
        private Long supplierId;
        private String suspensionScope;
        private String suspensionStatus;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
        public String getSuspensionScope() { return suspensionScope; }
        public void setSuspensionScope(String suspensionScope) { this.suspensionScope = suspensionScope; }
        public String getSuspensionStatus() { return suspensionStatus; }
        public void setSuspensionStatus(String suspensionStatus) { this.suspensionStatus = suspensionStatus; }
    }

    public static class RestrictionQuery
    {
        private String keyword;
        private Long supplierId;
        private String restrictionType;
        private String actionCode;
        private String restrictionStatus;
        private String targetType;
        private Long materialId;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
        public String getRestrictionType() { return restrictionType; }
        public void setRestrictionType(String restrictionType) { this.restrictionType = restrictionType; }
        public String getActionCode() { return actionCode; }
        public void setActionCode(String actionCode) { this.actionCode = actionCode; }
        public String getRestrictionStatus() { return restrictionStatus; }
        public void setRestrictionStatus(String restrictionStatus) { this.restrictionStatus = restrictionStatus; }
        public String getTargetType() { return targetType; }
        public void setTargetType(String targetType) { this.targetType = targetType; }
        public Long getMaterialId() { return materialId; }
        public void setMaterialId(Long materialId) { this.materialId = materialId; }
    }

    public static class ImpactQuery
    {
        private String keyword;
        private Long supplierId;
        private String sourceSystem;
        private String sourceOrderId;
        private String impactStatus;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
        public String getSourceSystem() { return sourceSystem; }
        public void setSourceSystem(String sourceSystem) { this.sourceSystem = sourceSystem; }
        public String getSourceOrderId() { return sourceOrderId; }
        public void setSourceOrderId(String sourceOrderId) { this.sourceOrderId = sourceOrderId; }
        public String getImpactStatus() { return impactStatus; }
        public void setImpactStatus(String impactStatus) { this.impactStatus = impactStatus; }
    }

    public record RuleItemInput(
            String dimensionCode,
            String metricCode,
            String metricName,
            BigDecimal weight,
            String scoringMethod,
            String thresholdConfig,
            String dataSource,
            String sourceMetricCode,
            String missingStrategy,
            Integer isEnabled,
            Integer sortOrder)
    {
    }

    public record RuleCreateRequest(
            @NotBlank(message = "规则编码不能为空") @Size(max = 48, message = "规则编码长度不能超过48") String ruleCode,
            @NotBlank(message = "规则名称不能为空") @Size(max = 128, message = "规则名称长度不能超过128") String ruleName,
            @NotBlank(message = "评估范围不能为空") String assessmentScope,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expireAt,
            BigDecimal lowMaxScore,
            BigDecimal mediumMaxScore,
            BigDecimal highMaxScore,
            BigDecimal criticalMinScore,
            @Valid List<RuleItemInput> items)
    {
    }

    public record HardTriggerCreateRequest(
            @NotBlank(message = "触发编码不能为空") @Size(max = 48, message = "触发编码长度不能超过48") String triggerCode,
            @NotBlank(message = "触发名称不能为空") @Size(max = 128, message = "触发名称长度不能超过128") String triggerName,
            @NotBlank(message = "目标类型不能为空") String targetType,
            @NotBlank(message = "事件类型不能为空") @Size(max = 48, message = "事件类型长度不能超过48") String eventType,
            @NotBlank(message = "触发条件不能为空") String triggerCondition,
            @NotBlank(message = "触发等级不能为空") String triggeredLevel,
            @NotBlank(message = "触发动作不能为空") String actionCode,
            Integer emergencyFlag,
            Integer approvalRequired)
    {
    }

    public record MetricInput(
            String metricCode,
            BigDecimal actualValue,
            BigDecimal targetValue,
            String dataStatus,
            String sourceSystem,
            String sourceReferenceId,
            String sourceVersion,
            String metricSnapshot)
    {
    }

    public record EventLinkInput(
            @NotNull(message = "关联风险事件ID不能为空") Long riskEventId,
            String relationType,
            BigDecimal contributionScore,
            Integer includedFlag,
            @Size(max = 500, message = "排除原因长度不能超过500") String exclusionReason)
    {
    }

    public record AssessmentCreateRequest(
            @NotNull(message = "供应商ID不能为空") Long supplierId,
            @NotBlank(message = "评估目标类型不能为空") String targetType,
            Long targetId,
            Long ruleId,
            String assessmentType,
            Long previousAssessmentId,
            List<MetricInput> metrics,
            List<EventLinkInput> eventLinks)
    {
    }

    public record EventCreateRequest(
            @NotBlank(message = "风险事件类型不能为空") @Size(max = 48, message = "风险事件类型长度不能超过48") String eventType,
            @NotBlank(message = "风险事件目标类型不能为空") String targetType,
            @NotNull(message = "风险事件目标ID不能为空") Long targetId,
            Long supplierId,
            @Size(max = 32, message = "来源系统长度不能超过32") String sourceSystem,
            @Size(max = 128, message = "来源事件ID长度不能超过128") String sourceEventId,
            @Size(max = 64, message = "来源事件版本长度不能超过64") String sourceEventVersion,
            @NotBlank(message = "风险事件等级不能为空") String eventLevel,
            @NotBlank(message = "风险事件标题不能为空") @Size(max = 200, message = "风险事件标题长度不能超过200") String eventTitle,
            @Size(max = 2000, message = "风险事件描述长度不能超过2000") String eventDescription,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime occurredAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime detectedAt,
            Long evidenceFileId)
    {
    }

    public record EventActionRequest(
            @NotBlank(message = "处理动作类型不能为空") @Size(max = 32, message = "处理动作类型长度不能超过32") String actionType,
            @NotBlank(message = "处理结果不能为空") String actionResult,
            @Size(max = 2000, message = "处理说明长度不能超过2000") String actionDescription,
            String operatorType,
            @Size(max = 128, message = "操作人标识长度不能超过128") String operatorId,
            Long evidenceFileId)
    {
    }

    public record EventStatusRequest(
            @NotBlank(message = "风险事件状态不能为空") String eventStatus,
            @Size(max = 1000, message = "原因长度不能超过1000") String reason)
    {
    }

    public record OperationReasonRequest(
            @Size(max = 1000, message = "原因长度不能超过1000") String reason)
    {
    }

    public record SuspensionCreateRequest(
            @NotNull(message = "供应商ID不能为空") Long supplierId,
            @NotBlank(message = "暂停范围不能为空") String suspensionScope,
            String targetType,
            Long targetId,
            @NotBlank(message = "暂停原因类型不能为空") @Size(max = 32, message = "暂停原因类型长度不能超过32") String suspensionReasonType,
            Long riskEventId,
            Long riskAssessmentId,
            Integer approvalRequired,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime plannedRestoreAt,
            @NotBlank(message = "暂停原因不能为空") @Size(max = 2000, message = "暂停原因长度不能超过2000") String suspensionReason,
            Boolean emergencyImmediate)
    {
    }

    public record RestrictionCreateRequest(
            @NotNull(message = "供应商ID不能为空") Long supplierId,
            @NotBlank(message = "限制类型不能为空") String restrictionType,
            @NotBlank(message = "限制目标类型不能为空") String targetType,
            Long targetId,
            Long materialId,
            Long sourceId,
            Long sourceSiteId,
            Long receiveLocationId,
            @NotBlank(message = "限制动作不能为空") String actionCode,
            @NotBlank(message = "限制来源类型不能为空") String sourceType,
            @Size(max = 128, message = "限制来源标识长度不能超过128") String sourceIdRef,
            Integer ruleVersion,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expireAt,
            Boolean immediate)
    {
    }

    public record RestrictionReleaseRequest(
            @NotBlank(message = "解除原因不能为空") @Size(max = 1000, message = "解除原因长度不能超过1000") String reason)
    {
    }

    public record ImpactItemInput(
            @NotBlank(message = "订单行ID不能为空") @Size(max = 128, message = "订单行ID长度不能超过128") String sourceOrderLineId,
            @Size(max = 48, message = "订单行号长度不能超过48") String sourceOrderLineNo,
            @NotNull(message = "物料ID不能为空") Long materialId,
            Long supplyQualificationId,
            Long qualificationVersionId,
            Long sourceId,
            Long sourceSiteId,
            Long receiveLocationId,
            @NotNull(message = "订单数量不能为空") BigDecimal orderedQuantity,
            @NotNull(message = "已发货数量不能为空") BigDecimal deliveredQuantity,
            @NotNull(message = "已收货数量不能为空") BigDecimal receivedQuantity,
            @NotNull(message = "未履约数量不能为空") BigDecimal unfulfilledQuantity,
            @NotBlank(message = "采购影响处置状态不能为空") String impactStatus,
            @Size(max = 1000, message = "处置原因长度不能超过1000") String decisionReason)
    {
    }

    public record PurchaseImpactCreateRequest(
            @NotNull(message = "供应商ID不能为空") Long supplierId,
            @NotBlank(message = "来源系统不能为空") @Size(max = 32, message = "来源系统长度不能超过32") String sourceSystem,
            @NotBlank(message = "来源订单ID不能为空") @Size(max = 128, message = "来源订单ID长度不能超过128") String sourceOrderId,
            @Size(max = 64, message = "来源订单版本长度不能超过64") String sourceOrderVersion,
            Long riskEventId,
            Long riskAssessmentId,
            Long restrictionId,
            @NotBlank(message = "采购影响状态不能为空") String impactStatus,
            @Size(max = 2000, message = "影响摘要长度不能超过2000") String impactSummary,
            @Valid List<ImpactItemInput> items)
    {
    }

    public record ImpactDecisionRequest(
            @NotBlank(message = "采购影响状态不能为空") String impactStatus,
            @Size(max = 2000, message = "影响摘要长度不能超过2000") String impactSummary,
            Boolean resolved)
    {
    }

    public record ImpactItemDecisionRequest(
            @NotBlank(message = "采购影响处置状态不能为空") String impactStatus,
            @Size(max = 1000, message = "处置原因长度不能超过1000") String decisionReason,
            BigDecimal orderedQuantity,
            BigDecimal deliveredQuantity,
            BigDecimal receivedQuantity,
            BigDecimal unfulfilledQuantity,
            Boolean authoritativeQuantityConfirmed)
    {
    }

    public record PurchasePermissionRequest(
            @NotNull(message = "供应商ID不能为空") Long supplierId,
            Long materialId,
            @NotBlank(message = "采购动作不能为空") String actionCode,
            Long supplyQualificationId,
            Long sourceId,
            Long sourceSiteId,
            Long receiveLocationId)
    {
    }
}
