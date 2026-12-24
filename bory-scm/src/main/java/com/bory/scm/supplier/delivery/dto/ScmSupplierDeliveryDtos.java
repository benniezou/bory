package com.bory.scm.supplier.delivery.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public final class ScmSupplierDeliveryDtos
{
    private ScmSupplierDeliveryDtos()
    {
    }

    public static class PlanQuery
    {
        private String keyword;
        private Long supplierId;
        private String planStatus;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
        public String getPlanStatus() { return planStatus; }
        public void setPlanStatus(String planStatus) { this.planStatus = planStatus; }
    }

    public record PlanCreateRequest(
            @NotNull Long orderId,
            @NotNull Long orderLineId,
            @NotNull BigDecimal plannedQuantity,
            @NotNull LocalDate plannedDeliveryDate,
            LocalDateTime plannedDeliveryTime,
            @NotBlank String sourceType,
            String changeReason,
            @NotBlank String submittedByType,
            @NotBlank String submittedById,
            @NotNull LocalDateTime submittedAt)
    {
    }

    public record PlanVersionRequest(
            @NotNull BigDecimal plannedQuantity,
            @NotNull LocalDate plannedDeliveryDate,
            LocalDateTime plannedDeliveryTime,
            @NotBlank String sourceType,
            String changeReason,
            @NotBlank String submittedByType,
            @NotBlank String submittedById,
            @NotNull LocalDateTime submittedAt)
    {
    }

    public static class AppointmentQuery
    {
        private String keyword;
        private Long supplierId;
        private String appointmentStatus;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
        public String getAppointmentStatus() { return appointmentStatus; }
        public void setAppointmentStatus(String appointmentStatus) { this.appointmentStatus = appointmentStatus; }
    }

    public record AppointmentLineRequest(
            @NotNull Long orderLineId,
            Long deliveryPlanId,
            @NotNull Long materialId,
            @NotNull BigDecimal plannedQuantity,
            @NotBlank String unitCode,
            Integer packageCount,
            String remark)
    {
    }

    public record AppointmentCreateRequest(
            @NotNull Long supplierId,
            Long supplierSiteId,
            @NotNull Long receiveLocationId,
            @NotNull LocalDate appointmentDate,
            @NotNull LocalDateTime startAt,
            @NotNull LocalDateTime endAt,
            Long resourceId,
            String vehicleNo,
            String driverName,
            String driverPhone,
            Integer estimatedPackageCount,
            BigDecimal estimatedQuantity,
            String requestId,
            String supplierRemark,
            @Valid @NotEmpty List<AppointmentLineRequest> lines)
    {
    }

    public record ResourceCreateRequest(
            @NotBlank String resourceName,
            @NotNull Long receiveLocationId,
            @NotBlank String resourceType,
            String capacityUnit,
            BigDecimal defaultCapacity,
            Integer maxVehicleCount,
            Integer bookingIntervalMinutes,
            String description)
    {
    }

    public record CapacityCreateRequest(
            @NotNull Long resourceId,
            @NotNull Integer weekday,
            @NotNull LocalTime startTime,
            @NotNull LocalTime endTime,
            @NotNull BigDecimal capacityValue,
            @NotBlank String capacityUnit,
            Integer maxAppointmentCount,
            @NotNull LocalDateTime effectiveAt,
            LocalDateTime expireAt)
    {
    }

    public static class AsnQuery
    {
        private String keyword;
        private Long supplierId;
        private String asnStatus;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
        public String getAsnStatus() { return asnStatus; }
        public void setAsnStatus(String asnStatus) { this.asnStatus = asnStatus; }
    }

    public record AsnLineRequest(
            @NotNull Long orderLineId,
            @NotNull Long materialId,
            @NotBlank String materialCodeSnapshot,
            Long supplyQualificationId,
            Long qualificationVersionId,
            Long sourceId,
            Long sourceSiteId,
            Long supplierSiteId,
            @NotNull Long receiveLocationId,
            String supplierBatchNo,
            String manufacturerBatchNo,
            @NotNull BigDecimal shipmentQuantity,
            @NotBlank String unitCode,
            Integer packageCount,
            LocalDate productionDate,
            LocalDate expiryDate,
            String remark)
    {
    }

    public record AsnCreateRequest(
            @NotNull Long supplierOrderId,
            @NotNull Long supplierId,
            Long supplierSiteId,
            Long sourceId,
            Long sourceSiteId,
            @NotNull Long receiveLocationId,
            @NotNull Integer appointmentRequired,
            @NotNull LocalDateTime shipmentDate,
            LocalDateTime estimatedArrivalAt,
            String logisticsCompany,
            String vehicleNo,
            String trackingNo,
            String sourceSystem,
            String sourceAsnId,
            String sourceRequestId,
            @NotBlank String submittedByType,
            @NotBlank String submittedById,
            @Valid @NotEmpty List<AsnLineRequest> lines)
    {
    }

    public record AsnReviseRequest(
            @NotBlank String changeReason,
            @NotNull LocalDateTime shipmentDate,
            LocalDateTime estimatedArrivalAt,
            String logisticsCompany,
            String vehicleNo,
            String trackingNo,
            @NotBlank String submittedByType,
            @NotBlank String submittedById)
    {
    }

    public record ReceiptFeedbackRequest(
            @NotNull Long asnId,
            @NotNull Long asnLineId,
            @NotBlank String sourceSystem,
            @NotBlank String sourceEventId,
            @NotBlank String wmsReceiptId,
            @NotBlank String wmsReceiptLineId,
            String sourceVersion,
            @NotNull BigDecimal receivedQuantity,
            BigDecimal acceptedQuantity,
            BigDecimal rejectedQuantity,
            @NotBlank String receiptStatus,
            @NotNull LocalDateTime receivedAt)
    {
    }
}
