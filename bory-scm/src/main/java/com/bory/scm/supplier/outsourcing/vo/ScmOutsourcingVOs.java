package com.bory.scm.supplier.outsourcing.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.scm.supplier.outsourcing.domain.ScmOutsourcingMaterialFeedback;
import com.bory.scm.supplier.outsourcing.domain.ScmOutsourcingOrder;
import com.bory.scm.supplier.outsourcing.domain.ScmOutsourcingProgress;
import com.bory.scm.supplier.outsourcing.domain.ScmOutsourcingTaskRel;

public final class ScmOutsourcingVOs
{
    private ScmOutsourcingVOs()
    {
    }

    public record OrderVO(Long id, String outsourcingCode, String sourceSystem,
            String sourceOrderId, String sourceOrderCode, String sourceOrderLineId,
            String sourceVersion, Long supplierId, Long sourceId, Long sourceSiteId,
            Long materialId, String outsourcingType, BigDecimal plannedQuantity,
            BigDecimal completedQuantitySnapshot,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime plannedStartAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime plannedFinishAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime actualFinishAt,
            String collaborationStatus,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime lastProgressAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updatedAt)
    {
        public static OrderVO from(ScmOutsourcingOrder o)
        {
            return new OrderVO(o.getId(), o.getOutsourcingCode(), o.getSourceSystem(),
                    o.getSourceOrderId(), o.getSourceOrderCode(), o.getSourceOrderLineId(),
                    o.getSourceVersion(), o.getSupplierId(), o.getSourceId(), o.getSourceSiteId(),
                    o.getMaterialId(), o.getOutsourcingType(), o.getPlannedQuantity(),
                    o.getCompletedQuantitySnapshot(), o.getPlannedStartAt(),
                    o.getPlannedFinishAt(), o.getActualFinishAt(), o.getCollaborationStatus(),
                    o.getLastProgressAt(), o.getCreatedAt(), o.getUpdatedAt());
        }
    }

    public record ProgressVO(Long id, String progressCode, Long outsourcingOrderId,
            Long supplierId, Integer progressRound, String progressStage,
            BigDecimal plannedQuantity, BigDecimal completedQuantity,
            BigDecimal reportedQuantity,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expectedFinishAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime actualFinishAt,
            String progressDescription, Integer delayFlag, String delayReason,
            String sourceRequestId, String submittedByType, String submittedById,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime submittedAt,
            String reviewStatus, Long reviewedBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime reviewedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static ProgressVO from(ScmOutsourcingProgress p)
        {
            return new ProgressVO(p.getId(), p.getProgressCode(), p.getOutsourcingOrderId(),
                    p.getSupplierId(), p.getProgressRound(), p.getProgressStage(),
                    p.getPlannedQuantity(), p.getCompletedQuantity(), p.getReportedQuantity(),
                    p.getExpectedFinishAt(), p.getActualFinishAt(), p.getProgressDescription(),
                    p.getDelayFlag(), p.getDelayReason(), p.getSourceRequestId(),
                    p.getSubmittedByType(), p.getSubmittedById(), p.getSubmittedAt(),
                    p.getReviewStatus(), p.getReviewedBy(), p.getReviewedAt(), p.getCreatedAt());
        }
    }

    public record MaterialFeedbackVO(Long id, String feedbackCode, Long outsourcingOrderId,
            Long supplierId, Long materialId, String materialCodeSnapshot, String feedbackType,
            String sourceSystem, String sourceEventId, String sourceDocumentId,
            String wmsTransactionId, String batchNo, BigDecimal feedbackQuantity,
            String unitCode, String feedbackStatus,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime occurredAt,
            String submittedByType, String submittedById, String feedbackSnapshot,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static MaterialFeedbackVO from(ScmOutsourcingMaterialFeedback f)
        {
            return new MaterialFeedbackVO(f.getId(), f.getFeedbackCode(),
                    f.getOutsourcingOrderId(), f.getSupplierId(), f.getMaterialId(),
                    f.getMaterialCodeSnapshot(), f.getFeedbackType(), f.getSourceSystem(),
                    f.getSourceEventId(), f.getSourceDocumentId(), f.getWmsTransactionId(),
                    f.getBatchNo(), f.getFeedbackQuantity(), f.getUnitCode(),
                    f.getFeedbackStatus(), f.getOccurredAt(), f.getSubmittedByType(),
                    f.getSubmittedById(), f.getFeedbackSnapshot(), f.getCreatedAt());
        }
    }

    public record TaskRelationVO(Long id, Long outsourcingOrderId, String sourceSystem,
            String mesTaskId, String mesTaskCode, String mesTaskVersion, String relationType,
            BigDecimal relatedQuantity, String relationStatus,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static TaskRelationVO from(ScmOutsourcingTaskRel r)
        {
            return new TaskRelationVO(r.getId(), r.getOutsourcingOrderId(), r.getSourceSystem(),
                    r.getMesTaskId(), r.getMesTaskCode(), r.getMesTaskVersion(),
                    r.getRelationType(), r.getRelatedQuantity(), r.getRelationStatus(),
                    r.getCreatedAt());
        }
    }

    public record OrderDetailVO(OrderVO order, List<ProgressVO> progressList,
            List<MaterialFeedbackVO> materialFeedbacks, List<TaskRelationVO> taskRelations)
    {
    }
}
