package com.bory.scm.supplier.risk.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.bory.scm.supplier.risk.domain.ScmSupplierBusinessRestriction;
import com.bory.scm.supplier.risk.domain.ScmSupplierBusinessRestrictionHistory;
import com.bory.scm.supplier.risk.domain.ScmSupplierPurchaseImpact;
import com.bory.scm.supplier.risk.domain.ScmSupplierPurchaseImpactItem;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskAssessment;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskAssessmentItem;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskEvent;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskEventAction;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskEventAssessmentRel;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskHardTriggerRule;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskRule;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskRuleItem;
import com.bory.scm.supplier.risk.domain.ScmSupplierSuspension;
import com.bory.scm.supplier.risk.domain.ScmSupplierSuspensionHistory;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * SCM G09 供应商风险领域响应对象。
 */
public final class ScmSupplierRiskVOs
{
    private ScmSupplierRiskVOs()
    {
    }

    public record RuleVO(
            Long id,
            String ruleCode,
            String ruleName,
            Integer versionNo,
            String assessmentScope,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expireAt,
            BigDecimal lowMaxScore,
            BigDecimal mediumMaxScore,
            BigDecimal highMaxScore,
            BigDecimal criticalMinScore,
            String ruleStatus,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static RuleVO from(ScmSupplierRiskRule rule)
        {
            return new RuleVO(rule.getId(), rule.getRuleCode(), rule.getRuleName(), rule.getVersionNo(),
                    rule.getAssessmentScope(), rule.getEffectiveAt(), rule.getExpireAt(),
                    rule.getLowMaxScore(), rule.getMediumMaxScore(), rule.getHighMaxScore(),
                    rule.getCriticalMinScore(), rule.getRuleStatus(), rule.getCreatedAt());
        }
    }

    public record RuleItemVO(
            Long id,
            Long ruleId,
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
        public static RuleItemVO from(ScmSupplierRiskRuleItem item)
        {
            return new RuleItemVO(item.getId(), item.getRuleId(), item.getDimensionCode(),
                    item.getMetricCode(), item.getMetricName(), item.getWeight(), item.getScoringMethod(),
                    item.getThresholdConfig(), item.getDataSource(), item.getSourceMetricCode(),
                    item.getMissingStrategy(), item.getIsEnabled(), item.getSortOrder());
        }
    }

    public record RuleDetailVO(RuleVO rule, List<RuleItemVO> items)
    {
    }

    public record HardTriggerRuleVO(
            Long id,
            String triggerCode,
            String triggerName,
            String targetType,
            String eventType,
            String triggerCondition,
            String triggeredLevel,
            String actionCode,
            Integer emergencyFlag,
            Integer approvalRequired,
            String ruleStatus,
            Integer versionNo,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static HardTriggerRuleVO from(ScmSupplierRiskHardTriggerRule rule)
        {
            return new HardTriggerRuleVO(rule.getId(), rule.getTriggerCode(), rule.getTriggerName(),
                    rule.getTargetType(), rule.getEventType(), rule.getTriggerCondition(),
                    rule.getTriggeredLevel(), rule.getActionCode(), rule.getEmergencyFlag(),
                    rule.getApprovalRequired(), rule.getRuleStatus(), rule.getVersionNo(),
                    rule.getCreatedAt());
        }
    }

    public record AssessmentVO(
            Long id,
            String assessmentCode,
            String targetType,
            Long targetId,
            Long supplierId,
            Long ruleId,
            Integer ruleVersionNo,
            String assessmentType,
            BigDecimal assessmentScore,
            String riskLevel,
            Integer hardTriggerFlag,
            Integer hardTriggerCount,
            Long previousAssessmentId,
            String assessmentSnapshot,
            Integer snapshotSchemaVersion,
            String snapshotDigest,
            String assessmentStatus,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime assessedAt,
            Long confirmedBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime confirmedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static AssessmentVO from(ScmSupplierRiskAssessment assessment)
        {
            return new AssessmentVO(assessment.getId(), assessment.getAssessmentCode(),
                    assessment.getTargetType(), assessment.getTargetId(), assessment.getSupplierId(),
                    assessment.getRuleId(), assessment.getRuleVersionNo(), assessment.getAssessmentType(),
                    assessment.getAssessmentScore(), assessment.getRiskLevel(),
                    assessment.getHardTriggerFlag(), assessment.getHardTriggerCount(),
                    assessment.getPreviousAssessmentId(), assessment.getAssessmentSnapshot(),
                    assessment.getSnapshotSchemaVersion(), assessment.getSnapshotDigest(),
                    assessment.getAssessmentStatus(), assessment.getAssessedAt(),
                    assessment.getConfirmedBy(), assessment.getConfirmedAt(), assessment.getCreatedAt());
        }
    }

    public record AssessmentItemVO(
            Long id,
            Long assessmentId,
            String dimensionCode,
            String metricCode,
            String metricName,
            BigDecimal actualValue,
            BigDecimal targetValue,
            BigDecimal metricScore,
            BigDecimal weightSnapshot,
            BigDecimal weightedScore,
            String dataStatus,
            String sourceSystem,
            String sourceReferenceId,
            String sourceVersion,
            String metricSnapshot,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static AssessmentItemVO from(ScmSupplierRiskAssessmentItem item)
        {
            return new AssessmentItemVO(item.getId(), item.getAssessmentId(), item.getDimensionCode(),
                    item.getMetricCode(), item.getMetricName(), item.getActualValue(),
                    item.getTargetValue(), item.getMetricScore(), item.getWeightSnapshot(),
                    item.getWeightedScore(), item.getDataStatus(), item.getSourceSystem(),
                    item.getSourceReferenceId(), item.getSourceVersion(), item.getMetricSnapshot(),
                    item.getCreatedAt());
        }
    }

    public record AssessmentEventRelVO(
            Long id,
            Long riskEventId,
            Long assessmentId,
            String relationType,
            BigDecimal contributionScore,
            Integer includedFlag,
            String exclusionReason,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static AssessmentEventRelVO from(ScmSupplierRiskEventAssessmentRel rel)
        {
            return new AssessmentEventRelVO(rel.getId(), rel.getRiskEventId(), rel.getAssessmentId(),
                    rel.getRelationType(), rel.getContributionScore(), rel.getIncludedFlag(),
                    rel.getExclusionReason(), rel.getCreatedAt());
        }
    }

    public record AssessmentDetailVO(AssessmentVO assessment, List<AssessmentItemVO> items,
            List<AssessmentEventRelVO> eventRelations)
    {
    }

    public record EventVO(
            Long id,
            String eventCode,
            String eventType,
            String targetType,
            Long targetId,
            Long supplierId,
            String sourceSystem,
            String sourceEventId,
            String sourceEventVersion,
            String eventLevel,
            String eventTitle,
            String eventDescription,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime occurredAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime detectedAt,
            String eventStatus,
            Integer hardTriggerFlag,
            Long evidenceFileId,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime closedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static EventVO from(ScmSupplierRiskEvent event)
        {
            return new EventVO(event.getId(), event.getEventCode(), event.getEventType(),
                    event.getTargetType(), event.getTargetId(), event.getSupplierId(),
                    event.getSourceSystem(), event.getSourceEventId(), event.getSourceEventVersion(),
                    event.getEventLevel(), event.getEventTitle(), event.getEventDescription(),
                    event.getOccurredAt(), event.getDetectedAt(), event.getEventStatus(),
                    event.getHardTriggerFlag(), event.getEvidenceFileId(), event.getClosedAt(),
                    event.getCreatedAt());
        }
    }

    public record EventActionVO(
            Long id,
            Long riskEventId,
            Integer actionNo,
            String actionType,
            String actionResult,
            String actionDescription,
            String operatorType,
            String operatorId,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime operatedAt,
            Long evidenceFileId,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static EventActionVO from(ScmSupplierRiskEventAction action)
        {
            return new EventActionVO(action.getId(), action.getRiskEventId(), action.getActionNo(),
                    action.getActionType(), action.getActionResult(), action.getActionDescription(),
                    action.getOperatorType(), action.getOperatorId(), action.getOperatedAt(),
                    action.getEvidenceFileId(), action.getCreatedAt());
        }
    }

    public record EventDetailVO(EventVO event, List<EventActionVO> actions,
            List<AssessmentEventRelVO> assessmentRelations)
    {
    }

    public record SuspensionVO(
            Long id,
            String suspensionCode,
            Long supplierId,
            String suspensionScope,
            String targetType,
            Long targetId,
            String suspensionReasonType,
            Long riskEventId,
            Long riskAssessmentId,
            String suspensionStatus,
            Integer approvalRequired,
            Long approvedBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime approvedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime suspendedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime plannedRestoreAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime reinstatedAt,
            String suspensionReason,
            Long createdBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static SuspensionVO from(ScmSupplierSuspension suspension)
        {
            return new SuspensionVO(suspension.getId(), suspension.getSuspensionCode(),
                    suspension.getSupplierId(), suspension.getSuspensionScope(),
                    suspension.getTargetType(), suspension.getTargetId(),
                    suspension.getSuspensionReasonType(), suspension.getRiskEventId(),
                    suspension.getRiskAssessmentId(), suspension.getSuspensionStatus(),
                    suspension.getApprovalRequired(), suspension.getApprovedBy(),
                    suspension.getApprovedAt(), suspension.getSuspendedAt(),
                    suspension.getPlannedRestoreAt(), suspension.getReinstatedAt(),
                    suspension.getSuspensionReason(), suspension.getCreatedBy(),
                    suspension.getCreatedAt());
        }
    }

    public record SuspensionHistoryVO(
            Long id,
            Long suspensionId,
            Integer transitionNo,
            String oldStatus,
            String newStatus,
            String operationType,
            Long operatorId,
            String operationReason,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime operatedAt)
    {
        public static SuspensionHistoryVO from(ScmSupplierSuspensionHistory history)
        {
            return new SuspensionHistoryVO(history.getId(), history.getSuspensionId(),
                    history.getTransitionNo(), history.getOldStatus(), history.getNewStatus(),
                    history.getOperationType(), history.getOperatorId(), history.getOperationReason(),
                    history.getOperatedAt());
        }
    }

    public record SuspensionDetailVO(SuspensionVO suspension, List<SuspensionHistoryVO> histories)
    {
    }

    public record RestrictionVO(
            Long id,
            String restrictionCode,
            Long supplierId,
            String restrictionType,
            String targetType,
            Long targetId,
            Long materialId,
            Long sourceId,
            Long sourceSiteId,
            Long receiveLocationId,
            String actionCode,
            String sourceType,
            String sourceIdRef,
            Integer ruleVersion,
            String restrictionStatus,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expireAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime releaseAt,
            Long releaseBy,
            String releaseReason,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static RestrictionVO from(ScmSupplierBusinessRestriction restriction)
        {
            return new RestrictionVO(restriction.getId(), restriction.getRestrictionCode(),
                    restriction.getSupplierId(), restriction.getRestrictionType(),
                    restriction.getTargetType(), restriction.getTargetId(),
                    restriction.getMaterialId(), restriction.getSourceId(),
                    restriction.getSourceSiteId(), restriction.getReceiveLocationId(),
                    restriction.getActionCode(), restriction.getSourceType(),
                    restriction.getSourceIdRef(), restriction.getRuleVersion(),
                    restriction.getRestrictionStatus(), restriction.getEffectiveAt(),
                    restriction.getExpireAt(), restriction.getReleaseAt(),
                    restriction.getReleaseBy(), restriction.getReleaseReason(),
                    restriction.getCreatedAt());
        }
    }

    public record RestrictionHistoryVO(
            Long id,
            Long restrictionId,
            Integer transitionNo,
            String oldStatus,
            String newStatus,
            String operationType,
            Long operatorId,
            String operationReason,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime operatedAt)
    {
        public static RestrictionHistoryVO from(ScmSupplierBusinessRestrictionHistory history)
        {
            return new RestrictionHistoryVO(history.getId(), history.getRestrictionId(),
                    history.getTransitionNo(), history.getOldStatus(), history.getNewStatus(),
                    history.getOperationType(), history.getOperatorId(),
                    history.getOperationReason(), history.getOperatedAt());
        }
    }

    public record RestrictionDetailVO(RestrictionVO restriction, List<RestrictionHistoryVO> histories)
    {
    }

    public record ImpactVO(
            Long id,
            String impactCode,
            Long supplierId,
            String sourceSystem,
            String sourceOrderId,
            String sourceOrderVersion,
            Long riskEventId,
            Long riskAssessmentId,
            Long restrictionId,
            String impactStatus,
            String impactSummary,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime evaluatedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime resolvedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updatedAt)
    {
        public static ImpactVO from(ScmSupplierPurchaseImpact impact)
        {
            return new ImpactVO(impact.getId(), impact.getImpactCode(), impact.getSupplierId(),
                    impact.getSourceSystem(), impact.getSourceOrderId(), impact.getSourceOrderVersion(),
                    impact.getRiskEventId(), impact.getRiskAssessmentId(), impact.getRestrictionId(),
                    impact.getImpactStatus(), impact.getImpactSummary(), impact.getEvaluatedAt(),
                    impact.getResolvedAt(), impact.getCreatedAt(), impact.getUpdatedAt());
        }
    }

    public record ImpactItemVO(
            Long id,
            Long purchaseImpactId,
            String sourceOrderLineId,
            String sourceOrderLineNo,
            Long materialId,
            Long supplyQualificationId,
            Long qualificationVersionId,
            Long sourceId,
            Long sourceSiteId,
            Long receiveLocationId,
            BigDecimal orderedQuantity,
            BigDecimal deliveredQuantity,
            BigDecimal receivedQuantity,
            BigDecimal unfulfilledQuantity,
            String impactStatus,
            String decisionReason,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime evaluatedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static ImpactItemVO from(ScmSupplierPurchaseImpactItem item)
        {
            return new ImpactItemVO(item.getId(), item.getPurchaseImpactId(),
                    item.getSourceOrderLineId(), item.getSourceOrderLineNo(), item.getMaterialId(),
                    item.getSupplyQualificationId(), item.getQualificationVersionId(),
                    item.getSourceId(), item.getSourceSiteId(), item.getReceiveLocationId(),
                    item.getOrderedQuantity(), item.getDeliveredQuantity(),
                    item.getReceivedQuantity(), item.getUnfulfilledQuantity(),
                    item.getImpactStatus(), item.getDecisionReason(), item.getEvaluatedAt(),
                    item.getCreatedAt());
        }
    }

    public record ImpactDetailVO(ImpactVO impact, List<ImpactItemVO> items)
    {
    }

    public record PurchasePermissionVO(
            boolean allowed,
            String decision,
            String supplierId,
            String materialId,
            String qualificationId,
            List<String> reasonCodes,
            String checkedAt,
            String ruleVersion)
    {
    }
}
