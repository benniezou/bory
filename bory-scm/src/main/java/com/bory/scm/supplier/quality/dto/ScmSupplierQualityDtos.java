package com.bory.scm.supplier.quality.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public final class ScmSupplierQualityDtos
{
    private ScmSupplierQualityDtos()
    {
    }

    public static class IssueQuery
    {
        private String keyword;
        private Long supplierId;
        private String issueStatus;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
        public String getIssueStatus() { return issueStatus; }
        public void setIssueStatus(String issueStatus) { this.issueStatus = issueStatus; }
    }

    public record IssueCreateRequest(
            @NotBlank String sourceSystem,
            @NotBlank String sourceIssueId,
            String sourceIssueCode,
            String sourceVersion,
            @NotBlank String issueType,
            @NotBlank String issueLevel,
            Long materialId,
            Long supplierId,
            String supplierBatchNo,
            String manufacturerBatchNo,
            Long sourceId,
            Long sourceSiteId,
            Long asnId,
            Long asnLineId,
            @NotBlank String issueDescription,
            BigDecimal affectedQuantity,
            @NotNull LocalDateTime discoveredAt)
    {
    }

    public record ResponsibilityRequest(
            @NotNull Long supplierId,
            @NotBlank String responsibilityType,
            BigDecimal responsibilityRatio,
            @NotBlank String responsibilityStatus,
            Long sourceId,
            Long sourceSiteId,
            String remark,
            Long confirmedBy)
    {
    }

    public record ResponseCreateRequest(
            @NotNull Long supplierId,
            String sourceRequestId,
            @NotBlank String responseType,
            String problemAnalysis,
            String containmentAction,
            String correctiveAction,
            String preventiveAction,
            LocalDateTime expectedFinishAt,
            @NotBlank String submittedByType,
            @NotBlank String submittedById,
            @NotNull LocalDateTime submittedAt)
    {
    }

    public record ResponseReviewRequest(
            @NotBlank String reviewDecision,
            String reviewRemark)
    {
    }

    public record ActionCreateRequest(
            Long responseId,
            @NotNull Long supplierId,
            @NotBlank String actionType,
            @NotBlank String actionDescription,
            Long responsibleContactId,
            Long internalOwnerId,
            @NotNull LocalDateTime plannedFinishAt)
    {
    }
}
