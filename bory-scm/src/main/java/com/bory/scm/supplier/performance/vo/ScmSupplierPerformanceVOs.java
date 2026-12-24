package com.bory.scm.supplier.performance.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.scm.supplier.performance.domain.ScmSupplierPerformanceAdjustment;
import com.bory.scm.supplier.performance.domain.ScmSupplierPerformanceAssessment;
import com.bory.scm.supplier.performance.domain.ScmSupplierPerformanceMetric;
import com.bory.scm.supplier.performance.domain.ScmSupplierPerformanceRule;
import com.bory.scm.supplier.performance.domain.ScmSupplierPerformanceRuleItem;
import com.bory.scm.supplier.performance.domain.ScmSupplierPerformanceSnapshot;

public final class ScmSupplierPerformanceVOs
{
    private ScmSupplierPerformanceVOs()
    {
    }

    public record RuleVO(Long id, String ruleCode, String ruleName, Integer versionNo,
            String assessmentScope, String businessScopeCode, String assessmentCycle,
            BigDecimal minimumCompleteness, Integer allowPartialAssessment,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expireAt,
            String ruleStatus, String description, Long createdBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static RuleVO from(ScmSupplierPerformanceRule rule)
        {
            return new RuleVO(rule.getId(), rule.getRuleCode(), rule.getRuleName(), rule.getVersionNo(),
                    rule.getAssessmentScope(), rule.getBusinessScopeCode(), rule.getAssessmentCycle(),
                    rule.getMinimumCompleteness(), rule.getAllowPartialAssessment(), rule.getEffectiveAt(),
                    rule.getExpireAt(), rule.getRuleStatus(), rule.getDescription(), rule.getCreatedBy(),
                    rule.getCreatedAt());
        }
    }

    public record RuleItemVO(Long id, Long ruleId, String dimensionCode, String metricCode,
            String metricName, BigDecimal metricWeight, String scoringMethod, BigDecimal targetValue,
            BigDecimal warningThreshold, BigDecimal qualifiedThreshold, BigDecimal excellentThreshold,
            String dataSource, String sourceMetricCode, String missingStrategy, Integer isEnabled,
            Integer sortOrder, @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static RuleItemVO from(ScmSupplierPerformanceRuleItem item)
        {
            return new RuleItemVO(item.getId(), item.getRuleId(), item.getDimensionCode(),
                    item.getMetricCode(), item.getMetricName(), item.getMetricWeight(),
                    item.getScoringMethod(), item.getTargetValue(), item.getWarningThreshold(),
                    item.getQualifiedThreshold(), item.getExcellentThreshold(), item.getDataSource(),
                    item.getSourceMetricCode(), item.getMissingStrategy(), item.getIsEnabled(),
                    item.getSortOrder(), item.getCreatedAt());
        }
    }

    public record RuleDetailVO(RuleVO rule, List<RuleItemVO> items)
    {
    }

    public record AssessmentVO(Long id, String assessmentCode, Long supplierId,
            String assessmentScope, String businessScopeCode, String assessmentCycle,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate periodStart,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate periodEnd,
            Long ruleId, Integer ruleVersionNo, BigDecimal qualityScore, BigDecimal deliveryScore,
            BigDecimal costScore, BigDecimal serviceScore, BigDecimal cooperationScore,
            BigDecimal totalScore, String performanceGrade, BigDecimal dataCompleteness,
            Integer includedMetricCount, Integer excludedMetricCount, Long previousAssessmentId,
            String assessmentStatus, @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime assessedAt,
            Long reviewedBy, @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime reviewedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime confirmedAt, Integer isVoided,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static AssessmentVO from(ScmSupplierPerformanceAssessment assessment)
        {
            return new AssessmentVO(assessment.getId(), assessment.getAssessmentCode(),
                    assessment.getSupplierId(), assessment.getAssessmentScope(),
                    assessment.getBusinessScopeCode(), assessment.getAssessmentCycle(),
                    assessment.getPeriodStart(), assessment.getPeriodEnd(), assessment.getRuleId(),
                    assessment.getRuleVersionNo(), assessment.getQualityScore(),
                    assessment.getDeliveryScore(), assessment.getCostScore(),
                    assessment.getServiceScore(), assessment.getCooperationScore(),
                    assessment.getTotalScore(), assessment.getPerformanceGrade(),
                    assessment.getDataCompleteness(), assessment.getIncludedMetricCount(),
                    assessment.getExcludedMetricCount(), assessment.getPreviousAssessmentId(),
                    assessment.getAssessmentStatus(), assessment.getAssessedAt(),
                    assessment.getReviewedBy(), assessment.getReviewedAt(), assessment.getConfirmedAt(),
                    assessment.getIsVoided(), assessment.getCreatedAt());
        }
    }

    public record MetricVO(Long id, Long assessmentId, String dimensionCode, String metricCode,
            String metricName, BigDecimal actualValue, BigDecimal targetValue, BigDecimal metricScore,
            BigDecimal weightSnapshot, BigDecimal weightedScore, String dataStatus, String sourceSystem,
            String sourceMetricCode, String sourceReferenceId, String sourceVersion,
            String calculationSnapshot, @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static MetricVO from(ScmSupplierPerformanceMetric metric)
        {
            return new MetricVO(metric.getId(), metric.getAssessmentId(), metric.getDimensionCode(),
                    metric.getMetricCode(), metric.getMetricName(), metric.getActualValue(),
                    metric.getTargetValue(), metric.getMetricScore(), metric.getWeightSnapshot(),
                    metric.getWeightedScore(), metric.getDataStatus(), metric.getSourceSystem(),
                    metric.getSourceMetricCode(), metric.getSourceReferenceId(),
                    metric.getSourceVersion(), metric.getCalculationSnapshot(), metric.getCreatedAt());
        }
    }

    public record SnapshotVO(Long id, Long assessmentId, String collectionBatchId, String metricCode,
            String sourceSystem, String sourceReferenceType, String sourceReferenceId,
            String sourceVersion, String sourceEventId, Integer includedFlag, String exclusionReason,
            BigDecimal rawValue, BigDecimal normalizedValue, String snapshotData,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime collectedAt)
    {
        public static SnapshotVO from(ScmSupplierPerformanceSnapshot snapshot)
        {
            return new SnapshotVO(snapshot.getId(), snapshot.getAssessmentId(),
                    snapshot.getCollectionBatchId(), snapshot.getMetricCode(), snapshot.getSourceSystem(),
                    snapshot.getSourceReferenceType(), snapshot.getSourceReferenceId(),
                    snapshot.getSourceVersion(), snapshot.getSourceEventId(), snapshot.getIncludedFlag(),
                    snapshot.getExclusionReason(), snapshot.getRawValue(), snapshot.getNormalizedValue(),
                    snapshot.getSnapshotData(), snapshot.getCollectedAt());
        }
    }

    public record AdjustmentVO(Long id, String adjustmentCode, Long assessmentId, Long metricId,
            String adjustmentType, BigDecimal originalValue, BigDecimal adjustedValue,
            String adjustmentReason, Long evidenceFileId, String adjustmentStatus, Long applicantId,
            Long reviewedBy, @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime reviewedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static AdjustmentVO from(ScmSupplierPerformanceAdjustment adjustment)
        {
            return new AdjustmentVO(adjustment.getId(), adjustment.getAdjustmentCode(),
                    adjustment.getAssessmentId(), adjustment.getMetricId(),
                    adjustment.getAdjustmentType(), adjustment.getOriginalValue(),
                    adjustment.getAdjustedValue(), adjustment.getAdjustmentReason(),
                    adjustment.getEvidenceFileId(), adjustment.getAdjustmentStatus(),
                    adjustment.getApplicantId(), adjustment.getReviewedBy(),
                    adjustment.getReviewedAt(), adjustment.getCreatedAt());
        }
    }

    public record AssessmentDetailVO(AssessmentVO assessment, List<MetricVO> metrics,
            List<SnapshotVO> snapshots, List<AdjustmentVO> adjustments)
    {
    }
}
