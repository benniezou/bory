package com.bory.scm.supplier.quality.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.scm.supplier.quality.domain.ScmSupplierQualityAction;
import com.bory.scm.supplier.quality.domain.ScmSupplierQualityIssue;
import com.bory.scm.supplier.quality.domain.ScmSupplierQualityIssueRel;
import com.bory.scm.supplier.quality.domain.ScmSupplierQualityResponse;

public final class ScmSupplierQualityVOs
{
    private ScmSupplierQualityVOs()
    {
    }

    public record IssueVO(Long id, String issueCode, String sourceSystem, String sourceIssueId,
            String sourceIssueCode, String sourceVersion, String issueType, String issueLevel,
            Long materialId, Long supplierId, String supplierBatchNo, String manufacturerBatchNo,
            Long sourceId, Long sourceSiteId, Long asnId, Long asnLineId, String issueDescription,
            BigDecimal affectedQuantity, String issueStatus,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime discoveredAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime notifiedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime closedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static IssueVO from(ScmSupplierQualityIssue i)
        {
            return new IssueVO(i.getId(), i.getIssueCode(), i.getSourceSystem(), i.getSourceIssueId(),
                    i.getSourceIssueCode(), i.getSourceVersion(), i.getIssueType(), i.getIssueLevel(),
                    i.getMaterialId(), i.getSupplierId(), i.getSupplierBatchNo(),
                    i.getManufacturerBatchNo(), i.getSourceId(), i.getSourceSiteId(), i.getAsnId(),
                    i.getAsnLineId(), i.getIssueDescription(), i.getAffectedQuantity(),
                    i.getIssueStatus(), i.getDiscoveredAt(), i.getNotifiedAt(), i.getClosedAt(),
                    i.getCreatedAt());
        }
    }

    public record ResponsibilityVO(Long id, Long issueId, Long supplierId,
            String responsibilityType, BigDecimal responsibilityRatio, String responsibilityStatus,
            Long sourceId, Long sourceSiteId, String remark, Long confirmedBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime confirmedAt)
    {
        public static ResponsibilityVO from(ScmSupplierQualityIssueRel r)
        {
            return new ResponsibilityVO(r.getId(), r.getIssueId(), r.getSupplierId(),
                    r.getResponsibilityType(), r.getResponsibilityRatio(),
                    r.getResponsibilityStatus(), r.getSourceId(), r.getSourceSiteId(),
                    r.getRemark(), r.getConfirmedBy(), r.getConfirmedAt());
        }
    }

    public record ResponseVO(Long id, String responseCode, Long issueId, Long supplierId,
            Integer responseRound, String responseType, String problemAnalysis,
            String containmentAction, String correctiveAction, String preventiveAction,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expectedFinishAt,
            String responseStatus, String sourceRequestId, String submittedByType,
            String submittedById,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime submittedAt,
            Long reviewedBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime reviewedAt,
            String reviewRemark,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static ResponseVO from(ScmSupplierQualityResponse r)
        {
            return new ResponseVO(r.getId(), r.getResponseCode(), r.getIssueId(), r.getSupplierId(),
                    r.getResponseRound(), r.getResponseType(), r.getProblemAnalysis(),
                    r.getContainmentAction(), r.getCorrectiveAction(), r.getPreventiveAction(),
                    r.getExpectedFinishAt(), r.getResponseStatus(), r.getSourceRequestId(),
                    r.getSubmittedByType(), r.getSubmittedById(), r.getSubmittedAt(),
                    r.getReviewedBy(), r.getReviewedAt(), r.getReviewRemark(), r.getCreatedAt());
        }
    }

    public record ActionVO(Long id, String actionCode, Long issueId, Long responseId,
            Long supplierId, String actionType, String actionDescription,
            Long responsibleContactId, Long internalOwnerId,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime plannedFinishAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime actualFinishAt,
            String actionStatus, Long evidenceFileId, String verificationReferenceId,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updatedAt)
    {
        public static ActionVO from(ScmSupplierQualityAction a)
        {
            return new ActionVO(a.getId(), a.getActionCode(), a.getIssueId(), a.getResponseId(),
                    a.getSupplierId(), a.getActionType(), a.getActionDescription(),
                    a.getResponsibleContactId(), a.getInternalOwnerId(), a.getPlannedFinishAt(),
                    a.getActualFinishAt(), a.getActionStatus(), a.getEvidenceFileId(),
                    a.getVerificationReferenceId(), a.getCreatedAt(), a.getUpdatedAt());
        }
    }

    public record IssueDetailVO(IssueVO issue, List<ResponsibilityVO> responsibilities,
            List<ResponseVO> responses, List<ActionVO> actions)
    {
    }
}
