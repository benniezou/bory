package com.bory.scm.supplier.order.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public final class ScmSupplierOrderDtos
{
    private ScmSupplierOrderDtos()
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
            @NotBlank String sourceVersion,
            @NotNull Long supplierId,
            @NotBlank String orderType,
            @NotBlank String currencyCode,
            BigDecimal orderAmountSnapshot,
            @NotNull LocalDate orderDate,
            LocalDate requestedDeliveryDate,
            @NotBlank String orderStatusSnapshot,
            @Valid @NotEmpty List<OrderLineSyncRequest> lines)
    {
    }

    public record OrderLineSyncRequest(
            @NotBlank String sourceOrderLineId,
            @NotBlank String sourceOrderLineNo,
            @NotNull Long materialId,
            @NotBlank String materialCodeSnapshot,
            @NotBlank String materialNameSnapshot,
            String specificationSnapshot,
            @NotBlank String unitCode,
            @NotNull BigDecimal orderQuantity,
            LocalDate requestedDeliveryDate,
            Long sourceId,
            Long sourceSiteId,
            Long supplyQualificationId,
            Long qualificationVersionId,
            @NotNull Long receiveLocationId,
            @NotBlank String lineStatusSnapshot)
    {
    }

    public record ConfirmationCreateRequest(
            @NotBlank String confirmationType,
            @NotBlank String sourceSystem,
            @NotBlank String sourceRequestId,
            String supplierMessage,
            @NotBlank String submittedByType,
            @NotBlank String submittedById,
            @NotNull LocalDateTime submittedAt,
            @Valid @NotEmpty List<ConfirmationLineRequest> lines)
    {
    }

    public record ConfirmationLineRequest(
            @NotNull Long orderLineId,
            @NotNull BigDecimal confirmedQuantity,
            LocalDate confirmedDeliveryDate,
            String sourceRequestLineId,
            @NotBlank String lineConfirmationStatus)
    {
    }

    public record ConfirmationReviewRequest(
            @NotBlank String reviewDecision,
            String reviewRemark)
    {
    }
}
