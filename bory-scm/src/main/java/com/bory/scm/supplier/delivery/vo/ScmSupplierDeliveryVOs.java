package com.bory.scm.supplier.delivery.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.scm.supplier.delivery.domain.ScmDeliveryResource;
import com.bory.scm.supplier.delivery.domain.ScmDeliveryResourceCapacity;
import com.bory.scm.supplier.delivery.domain.ScmDeliveryResourceReservation;
import com.bory.scm.supplier.delivery.domain.ScmSupplierAsn;
import com.bory.scm.supplier.delivery.domain.ScmSupplierAsnLine;
import com.bory.scm.supplier.delivery.domain.ScmSupplierDeliveryAppointment;
import com.bory.scm.supplier.delivery.domain.ScmSupplierDeliveryAppointmentLine;
import com.bory.scm.supplier.delivery.domain.ScmSupplierDeliveryPlan;
import com.bory.scm.supplier.delivery.domain.ScmSupplierDeliveryPlanVersion;
import com.bory.scm.supplier.delivery.domain.ScmSupplierReceiptFeedback;

public final class ScmSupplierDeliveryVOs
{
    private ScmSupplierDeliveryVOs()
    {
    }

    public record DeliveryPlanVO(Long id, String planCode, Long supplierOrderId, Long orderLineId,
            Long supplierId, String planStatus, Long currentVersionId, BigDecimal plannedQuantity,
            BigDecimal confirmedQuantity, BigDecimal completedQuantity,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate plannedStartDate,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate plannedFinishDate, Integer lastVersionNo,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updatedAt)
    {
        public static DeliveryPlanVO from(ScmSupplierDeliveryPlan plan)
        {
            return new DeliveryPlanVO(plan.getId(), plan.getPlanCode(), plan.getSupplierOrderId(),
                    plan.getOrderLineId(), plan.getSupplierId(), plan.getPlanStatus(),
                    plan.getCurrentVersionId(), plan.getPlannedQuantity(),
                    plan.getConfirmedQuantity(), plan.getCompletedQuantity(),
                    plan.getPlannedStartDate(), plan.getPlannedFinishDate(),
                    plan.getLastVersionNo(), plan.getCreatedAt(), plan.getUpdatedAt());
        }
    }

    public record DeliveryPlanVersionVO(Long id, Long planId, Integer versionNo,
            BigDecimal plannedQuantity,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate plannedDeliveryDate,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime plannedDeliveryTime,
            String sourceType, String changeReason, String versionStatus, Integer snapshotSchemaVersion,
            String snapshotDigest, String submittedByType, String submittedById,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime submittedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static DeliveryPlanVersionVO from(ScmSupplierDeliveryPlanVersion version)
        {
            return new DeliveryPlanVersionVO(version.getId(), version.getPlanId(),
                    version.getVersionNo(), version.getPlannedQuantity(),
                    version.getPlannedDeliveryDate(), version.getPlannedDeliveryTime(),
                    version.getSourceType(), version.getChangeReason(), version.getVersionStatus(),
                    version.getSnapshotSchemaVersion(), version.getSnapshotDigest(),
                    version.getSubmittedByType(), version.getSubmittedById(),
                    version.getSubmittedAt(), version.getCreatedAt());
        }
    }

    public record DeliveryPlanDetailVO(DeliveryPlanVO plan, List<DeliveryPlanVersionVO> versions)
    {
    }

    public record AppointmentVO(Long id, String appointmentCode, Long supplierId,
            Long supplierSiteId, Long receiveLocationId,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate appointmentDate,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endAt,
            String appointmentStatus, Long resourceId, String vehicleNo, String driverName,
            String driverPhone, Integer estimatedPackageCount, BigDecimal estimatedQuantity,
            String requestId, String supplierRemark, Long reviewedBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime reviewedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static AppointmentVO from(ScmSupplierDeliveryAppointment a)
        {
            return new AppointmentVO(a.getId(), a.getAppointmentCode(), a.getSupplierId(),
                    a.getSupplierSiteId(), a.getReceiveLocationId(), a.getAppointmentDate(),
                    a.getAppointmentStartAt(), a.getAppointmentEndAt(), a.getAppointmentStatus(),
                    a.getResourceId(), a.getVehicleNo(), a.getDriverName(), a.getDriverPhone(),
                    a.getEstimatedPackageCount(), a.getEstimatedQuantity(), a.getRequestId(),
                    a.getSupplierRemark(), a.getReviewedBy(), a.getReviewedAt(), a.getCreatedAt());
        }
    }

    public record AppointmentLineVO(Long id, Long appointmentId, Long orderLineId,
            Long deliveryPlanId, Long materialId, BigDecimal plannedQuantity, String unitCode,
            Integer packageCount, String remark)
    {
        public static AppointmentLineVO from(ScmSupplierDeliveryAppointmentLine line)
        {
            return new AppointmentLineVO(line.getId(), line.getAppointmentId(),
                    line.getOrderLineId(), line.getDeliveryPlanId(), line.getMaterialId(),
                    line.getPlannedQuantity(), line.getUnitCode(), line.getPackageCount(),
                    line.getRemark());
        }
    }

    public record AppointmentDetailVO(AppointmentVO appointment, List<AppointmentLineVO> lines,
            List<ReservationVO> reservations)
    {
    }

    public record DeliveryResourceVO(Long id, String resourceCode, String resourceName,
            Long receiveLocationId, String resourceType, String capacityUnit,
            BigDecimal defaultCapacity, Integer maxVehicleCount, Integer bookingIntervalMinutes,
            String resourceStatus, String description)
    {
        public static DeliveryResourceVO from(ScmDeliveryResource r)
        {
            return new DeliveryResourceVO(r.getId(), r.getResourceCode(), r.getResourceName(),
                    r.getReceiveLocationId(), r.getResourceType(), r.getCapacityUnit(),
                    r.getDefaultCapacity(), r.getMaxVehicleCount(), r.getBookingIntervalMinutes(),
                    r.getResourceStatus(), r.getDescription());
        }
    }

    public record CapacityRuleVO(Long id, Long resourceId, String capacityRuleCode,
            Integer weekday, @JsonFormat(pattern = "HH:mm:ss") LocalTime startTime,
            @JsonFormat(pattern = "HH:mm:ss") LocalTime endTime, BigDecimal capacityValue,
            String capacityUnit, Integer maxAppointmentCount, String ruleStatus)
    {
        public static CapacityRuleVO from(ScmDeliveryResourceCapacity c)
        {
            return new CapacityRuleVO(c.getId(), c.getResourceId(), c.getCapacityRuleCode(),
                    c.getWeekday(), c.getStartTime(), c.getEndTime(), c.getCapacityValue(),
                    c.getCapacityUnit(), c.getMaxAppointmentCount(), c.getRuleStatus());
        }
    }

    public record ReservationVO(Long id, Long resourceId, Long appointmentId,
            String reservationCode,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endAt,
            BigDecimal reservedCapacity, String capacityUnit, String reservationStatus,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime releasedAt)
    {
        public static ReservationVO from(ScmDeliveryResourceReservation r)
        {
            return new ReservationVO(r.getId(), r.getResourceId(), r.getAppointmentId(),
                    r.getReservationCode(), r.getStartAt(), r.getEndAt(), r.getReservedCapacity(),
                    r.getCapacityUnit(), r.getReservationStatus(), r.getReleasedAt());
        }
    }

    public record AsnVO(Long id, String asnCode, Long supplierId, Long supplierOrderId,
            Long supplierSiteId, Long sourceId, Long sourceSiteId, Long receiveLocationId,
            Integer appointmentRequired,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime shipmentDate,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime estimatedArrivalAt,
            String logisticsCompany, String vehicleNo, String trackingNo, String asnStatus,
            Long currentVersionId, String sourceSystem, String sourceAsnId, String sourceRequestId,
            String submittedByType, String submittedById,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime submittedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static AsnVO from(ScmSupplierAsn a)
        {
            return new AsnVO(a.getId(), a.getAsnCode(), a.getSupplierId(), a.getSupplierOrderId(),
                    a.getSupplierSiteId(), a.getSourceId(), a.getSourceSiteId(),
                    a.getReceiveLocationId(), a.getAppointmentRequired(), a.getShipmentDate(),
                    a.getEstimatedArrivalAt(), a.getLogisticsCompany(), a.getVehicleNo(),
                    a.getTrackingNo(), a.getAsnStatus(), a.getCurrentVersionId(),
                    a.getSourceSystem(), a.getSourceAsnId(), a.getSourceRequestId(),
                    a.getSubmittedByType(), a.getSubmittedById(), a.getSubmittedAt(),
                    a.getCreatedAt());
        }
    }

    public record AsnLineVO(Long id, Long asnId, Integer lineNo, Long orderLineId,
            Long materialId, String materialCodeSnapshot, Long supplyQualificationId,
            Long qualificationVersionId, Long sourceId, Long sourceSiteId, Long supplierSiteId,
            Long receiveLocationId, String supplierBatchNo, String manufacturerBatchNo,
            BigDecimal shipmentQuantity, String unitCode, Integer packageCount,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate productionDate,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate expiryDate, String remark)
    {
        public static AsnLineVO from(ScmSupplierAsnLine l)
        {
            return new AsnLineVO(l.getId(), l.getAsnId(), l.getLineNo(), l.getOrderLineId(),
                    l.getMaterialId(), l.getMaterialCodeSnapshot(), l.getSupplyQualificationId(),
                    l.getQualificationVersionId(), l.getSourceId(), l.getSourceSiteId(),
                    l.getSupplierSiteId(), l.getReceiveLocationId(), l.getSupplierBatchNo(),
                    l.getManufacturerBatchNo(), l.getShipmentQuantity(), l.getUnitCode(),
                    l.getPackageCount(), l.getProductionDate(), l.getExpiryDate(), l.getRemark());
        }
    }

    public record AsnVersionVO(Long id, Long asnId, Integer versionNo, Integer snapshotSchemaVersion,
            String snapshotDigest, String changeReason, String versionStatus,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime submittedAt)
    {
    }

    public record AsnDetailVO(AsnVO asn, List<AsnLineVO> lines, List<Long> appointmentIds,
            List<AsnVersionVO> versions)
    {
    }

    public record ReceiptFeedbackVO(Long id, String feedbackCode, Long asnId, Long asnLineId,
            Long supplierOrderId, Long orderLineId, String sourceSystem, String sourceEventId,
            String wmsReceiptId, String wmsReceiptLineId, String sourceVersion,
            BigDecimal receivedQuantity, BigDecimal acceptedQuantity, BigDecimal rejectedQuantity,
            String receiptStatus,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime receivedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime processedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static ReceiptFeedbackVO from(ScmSupplierReceiptFeedback f)
        {
            return new ReceiptFeedbackVO(f.getId(), f.getFeedbackCode(), f.getAsnId(),
                    f.getAsnLineId(), f.getSupplierOrderId(), f.getOrderLineId(),
                    f.getSourceSystem(), f.getSourceEventId(), f.getWmsReceiptId(),
                    f.getWmsReceiptLineId(), f.getSourceVersion(), f.getReceivedQuantity(),
                    f.getAcceptedQuantity(), f.getRejectedQuantity(), f.getReceiptStatus(),
                    f.getReceivedAt(), f.getProcessedAt(), f.getCreatedAt());
        }
    }
}
