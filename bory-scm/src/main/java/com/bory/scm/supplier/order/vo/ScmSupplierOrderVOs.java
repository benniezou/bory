package com.bory.scm.supplier.order.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.scm.supplier.order.domain.ScmSupplierOrder;
import com.bory.scm.supplier.order.domain.ScmSupplierOrderConfirmation;
import com.bory.scm.supplier.order.domain.ScmSupplierOrderConfirmationLine;
import com.bory.scm.supplier.order.domain.ScmSupplierOrderLine;

public final class ScmSupplierOrderVOs
{
    private ScmSupplierOrderVOs()
    {
    }

    public record OrderVO(Long id, String scmOrderCode, String sourceSystem, String sourceOrderId,
            String sourceOrderCode, String sourceVersion, Long supplierId, String supplierCodeSnapshot,
            String supplierNameSnapshot, String orderType, String currencyCode,
            BigDecimal orderAmountSnapshot, @JsonFormat(pattern = "yyyy-MM-dd") LocalDate orderDate,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate requestedDeliveryDate,
            String orderStatusSnapshot, String collaborationStatus,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime lastSyncedAt,
            String sourceDigest,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updatedAt)
    {
        public static OrderVO from(ScmSupplierOrder order)
        {
            return new OrderVO(order.getId(), order.getScmOrderCode(), order.getSourceSystem(),
                    order.getSourceOrderId(), order.getSourceOrderCode(), order.getSourceVersion(),
                    order.getSupplierId(), order.getSupplierCodeSnapshot(),
                    order.getSupplierNameSnapshot(), order.getOrderType(), order.getCurrencyCode(),
                    order.getOrderAmountSnapshot(), order.getOrderDate(),
                    order.getRequestedDeliveryDate(), order.getOrderStatusSnapshot(),
                    order.getCollaborationStatus(), order.getLastSyncedAt(), order.getSourceDigest(),
                    order.getCreatedAt(), order.getUpdatedAt());
        }
    }

    public record OrderLineVO(Long id, Long supplierOrderId, String sourceOrderLineId,
            String sourceOrderLineNo, Long materialId, String materialCodeSnapshot,
            String materialNameSnapshot, String specificationSnapshot, String unitCode,
            BigDecimal orderQuantity, BigDecimal confirmedQuantity, BigDecimal deliveredQuantity,
            BigDecimal receivedQuantitySnapshot,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate requestedDeliveryDate,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate confirmedDeliveryDate,
            Long sourceId, Long sourceSiteId, Long supplyQualificationId, Long qualificationVersionId,
            Long receiveLocationId, String lineStatusSnapshot, String sourceVersion,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updatedAt)
    {
        public static OrderLineVO from(ScmSupplierOrderLine line)
        {
            return new OrderLineVO(line.getId(), line.getSupplierOrderId(),
                    line.getSourceOrderLineId(), line.getSourceOrderLineNo(), line.getMaterialId(),
                    line.getMaterialCodeSnapshot(), line.getMaterialNameSnapshot(),
                    line.getSpecificationSnapshot(), line.getUnitCode(), line.getOrderQuantity(),
                    line.getConfirmedQuantity(), line.getDeliveredQuantity(),
                    line.getReceivedQuantitySnapshot(), line.getRequestedDeliveryDate(),
                    line.getConfirmedDeliveryDate(), line.getSourceId(), line.getSourceSiteId(),
                    line.getSupplyQualificationId(), line.getQualificationVersionId(),
                    line.getReceiveLocationId(), line.getLineStatusSnapshot(), line.getSourceVersion(),
                    line.getUpdatedAt());
        }
    }

    public record ConfirmationVO(Long id, String confirmationCode, Long supplierOrderId,
            Long supplierId, Integer confirmationRound, String confirmationType,
            String confirmationStatus, String sourceRequestId, String sourceSystem,
            String supplierMessage, String submittedByType, String submittedById,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime submittedAt, Long reviewedBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime reviewedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static ConfirmationVO from(ScmSupplierOrderConfirmation confirmation)
        {
            return new ConfirmationVO(confirmation.getId(), confirmation.getConfirmationCode(),
                    confirmation.getSupplierOrderId(), confirmation.getSupplierId(),
                    confirmation.getConfirmationRound(), confirmation.getConfirmationType(),
                    confirmation.getConfirmationStatus(), confirmation.getSourceRequestId(),
                    confirmation.getSourceSystem(), confirmation.getSupplierMessage(),
                    confirmation.getSubmittedByType(), confirmation.getSubmittedById(),
                    confirmation.getSubmittedAt(), confirmation.getReviewedBy(),
                    confirmation.getReviewedAt(), confirmation.getCreatedAt());
        }
    }

    public record ConfirmationLineVO(Long id, Long confirmationId, Long orderLineId,
            BigDecimal confirmedQuantity,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate confirmedDeliveryDate,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate previousDeliveryDate,
            String changeReason, String lineConfirmationStatus, String sourceRequestLineId,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static ConfirmationLineVO from(ScmSupplierOrderConfirmationLine line)
        {
            return new ConfirmationLineVO(line.getId(), line.getConfirmationId(),
                    line.getOrderLineId(), line.getConfirmedQuantity(),
                    line.getConfirmedDeliveryDate(), line.getPreviousDeliveryDate(),
                    line.getChangeReason(), line.getLineConfirmationStatus(),
                    line.getSourceRequestLineId(), line.getCreatedAt());
        }
    }

    public record OrderDetailVO(OrderVO order, List<OrderLineVO> lines,
            List<ConfirmationVO> confirmations)
    {
    }
}
