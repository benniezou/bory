package com.bory.scm.supplier.outsourcing.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public final class ScmOutsourcingDtos
{
    private ScmOutsourcingDtos()
    {
    }

    public static class OrderQuery
    {
        private String keyword;
        private Long supplierId;
        private String collaborationStatus;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
        public String getCollaborationStatus() { return collaborationStatus; }
        public void setCollaborationStatus(String collaborationStatus) { this.collaborationStatus = collaborationStatus; }
    }

    public record OrderSyncRequest(
            @NotBlank String sourceSystem,
            @NotBlank String sourceOrderId,
            @NotBlank String sourceOrderCode,
            String sourceOrderLineId,
            @NotBlank String sourceVersion,
            @NotNull Long supplierId,
            Long sourceId,
            Long sourceSiteId,
            Long materialId,
            @NotBlank String outsourcingType,
            @NotNull BigDecimal plannedQuantity,
            BigDecimal completedQuantitySnapshot,
            LocalDateTime plannedStartAt,
            LocalDateTime plannedFinishAt)
    {
    }

    public record ProgressCreateRequest(
            String sourceRequestId,
            @NotBlank String progressStage,
            BigDecimal plannedQuantity,
            BigDecimal completedQuantity,
            BigDecimal reportedQuantity,
            LocalDateTime expectedFinishAt,
            LocalDateTime actualFinishAt,
            String progressDescription,
            Integer delayFlag,
            String delayReason,
            @NotBlank String submittedByType,
            @NotBlank String submittedById,
            @NotNull LocalDateTime submittedAt)
    {
    }

    public record ProgressReviewRequest(
            @NotBlank String reviewDecision,
            String reviewRemark)
    {
    }

    public record MaterialFeedbackRequest(
            @NotNull Long outsourcingOrderId,
            @NotNull Long supplierId,
            @NotNull Long materialId,
            @NotBlank String materialCodeSnapshot,
            @NotBlank String feedbackType,
            String sourceSystem,
            String sourceEventId,
            String sourceDocumentId,
            String wmsTransactionId,
            String batchNo,
            @NotNull BigDecimal feedbackQuantity,
            @NotBlank String unitCode,
            @NotNull LocalDateTime occurredAt,
            @NotBlank String submittedByType,
            @NotBlank String submittedById)
    {
    }

    public record TaskRelationRequest(
            String sourceSystem,
            @NotBlank String mesTaskId,
            String mesTaskCode,
            String mesTaskVersion,
            @NotBlank String relationType,
            BigDecimal relatedQuantity)
    {
    }
}
