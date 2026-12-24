package com.bory.scm.supplier.performance.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public final class ScmSupplierPerformanceDtos
{
    private ScmSupplierPerformanceDtos()
    {
    }

    public static class RuleQuery
    {
        private String keyword;
        private String assessmentScope;
        private String assessmentCycle;
        private String ruleStatus;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public String getAssessmentScope() { return assessmentScope; }
        public void setAssessmentScope(String assessmentScope) { this.assessmentScope = assessmentScope; }
        public String getAssessmentCycle() { return assessmentCycle; }
        public void setAssessmentCycle(String assessmentCycle) { this.assessmentCycle = assessmentCycle; }
        public String getRuleStatus() { return ruleStatus; }
        public void setRuleStatus(String ruleStatus) { this.ruleStatus = ruleStatus; }
    }

    public static class AssessmentQuery
    {
        private String keyword;
        private Long supplierId;
        private String assessmentScope;
        private String assessmentCycle;
        private String performanceGrade;
        private String assessmentStatus;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
        public String getAssessmentScope() { return assessmentScope; }
        public void setAssessmentScope(String assessmentScope) { this.assessmentScope = assessmentScope; }
        public String getAssessmentCycle() { return assessmentCycle; }
        public void setAssessmentCycle(String assessmentCycle) { this.assessmentCycle = assessmentCycle; }
        public String getPerformanceGrade() { return performanceGrade; }
        public void setPerformanceGrade(String performanceGrade) { this.performanceGrade = performanceGrade; }
        public String getAssessmentStatus() { return assessmentStatus; }
        public void setAssessmentStatus(String assessmentStatus) { this.assessmentStatus = assessmentStatus; }
    }

    public static class AdjustmentQuery
    {
        private Long assessmentId;
        private String adjustmentStatus;
        private String adjustmentType;

        public Long getAssessmentId() { return assessmentId; }
        public void setAssessmentId(Long assessmentId) { this.assessmentId = assessmentId; }
        public String getAdjustmentStatus() { return adjustmentStatus; }
        public void setAdjustmentStatus(String adjustmentStatus) { this.adjustmentStatus = adjustmentStatus; }
        public String getAdjustmentType() { return adjustmentType; }
        public void setAdjustmentType(String adjustmentType) { this.adjustmentType = adjustmentType; }
    }

    public record RuleItemInput(
            @NotBlank String dimensionCode,
            @NotBlank String metricCode,
            @NotBlank String metricName,
            @NotNull BigDecimal metricWeight,
            String scoringMethod,
            BigDecimal targetValue,
            BigDecimal warningThreshold,
            BigDecimal qualifiedThreshold,
            BigDecimal excellentThreshold,
            String dataSource,
            String sourceMetricCode,
            String missingStrategy,
            Integer isEnabled,
            Integer sortOrder)
    {
    }

    public record RuleCreateRequest(
            @NotBlank String ruleCode,
            @NotBlank String ruleName,
            @NotBlank String assessmentScope,
            String businessScopeCode,
            @NotBlank String assessmentCycle,
            @NotNull BigDecimal minimumCompleteness,
            Integer allowPartialAssessment,
            @NotNull LocalDateTime effectiveAt,
            LocalDateTime expireAt,
            String description,
            @NotEmpty @Valid List<RuleItemInput> items)
    {
    }

    public record MetricInput(
            String dimensionCode,
            @NotBlank String metricCode,
            BigDecimal actualValue,
            String dataStatus,
            String sourceSystem,
            String sourceMetricCode,
            String sourceReferenceId,
            String sourceVersion,
            String calculationSnapshot)
    {
    }

    public record SnapshotInput(
            @NotBlank String metricCode,
            @NotBlank String sourceSystem,
            @NotBlank String sourceReferenceType,
            @NotBlank String sourceReferenceId,
            String sourceVersion,
            String sourceEventId,
            Integer includedFlag,
            String exclusionReason,
            BigDecimal rawValue,
            BigDecimal normalizedValue,
            String snapshotData)
    {
    }

    public record AssessmentCreateRequest(
            @NotNull Long supplierId,
            String assessmentScope,
            String businessScopeCode,
            String assessmentCycle,
            @NotNull LocalDate periodStart,
            @NotNull LocalDate periodEnd,
            @NotNull Long ruleId,
            List<MetricInput> metrics,
            List<SnapshotInput> snapshots)
    {
    }

    public record AdjustmentCreateRequest(
            @NotNull Long assessmentId,
            Long metricId,
            @NotBlank String adjustmentType,
            BigDecimal originalValue,
            BigDecimal adjustedValue,
            @NotBlank String adjustmentReason,
            Long evidenceFileId)
    {
    }

    public record AdjustmentReviewRequest(@NotBlank String decision)
    {
    }
}
