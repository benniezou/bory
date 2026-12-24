package com.bory.scm.supplier.improvement.vo;

import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.scm.supplier.improvement.domain.ScmSupplierImprovementAction;
import com.bory.scm.supplier.improvement.domain.ScmSupplierImprovementPlan;
import com.bory.scm.supplier.improvement.domain.ScmSupplierImprovementVerification;

public final class ScmSupplierImprovementVOs
{
    private ScmSupplierImprovementVOs()
    {
    }

    public record PlanVO(Long id, String planCode, Long supplierId, String planName,
            String improvementType, String sourceType, Long sourceId, String sourceReferenceNo,
            String priority, String planStatus, String planDescription, String expectedResult,
            Long responsibleSupplierContactId, Long internalOwnerId,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime plannedStartAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime plannedFinishAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime actualFinishAt, Long createdBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updatedAt)
    {
        public static PlanVO from(ScmSupplierImprovementPlan plan)
        {
            return new PlanVO(plan.getId(), plan.getPlanCode(), plan.getSupplierId(),
                    plan.getPlanName(), plan.getImprovementType(), plan.getSourceType(),
                    plan.getSourceId(), plan.getSourceReferenceNo(), plan.getPriority(),
                    plan.getPlanStatus(), plan.getPlanDescription(), plan.getExpectedResult(),
                    plan.getResponsibleSupplierContactId(), plan.getInternalOwnerId(),
                    plan.getPlannedStartAt(), plan.getPlannedFinishAt(), plan.getActualFinishAt(),
                    plan.getCreatedBy(), plan.getCreatedAt(), plan.getUpdatedAt());
        }
    }

    public record ActionVO(Long id, Long planId, Integer actionNo, String actionTitle,
            String actionDescription, String responsibleType, String responsibleId, String actionStatus,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime plannedStartAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime plannedFinishAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime actualFinishAt,
            String completionResult, Long evidenceFileId,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime submittedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updatedAt)
    {
        public static ActionVO from(ScmSupplierImprovementAction action)
        {
            return new ActionVO(action.getId(), action.getPlanId(), action.getActionNo(),
                    action.getActionTitle(), action.getActionDescription(),
                    action.getResponsibleType(), action.getResponsibleId(), action.getActionStatus(),
                    action.getPlannedStartAt(), action.getPlannedFinishAt(),
                    action.getActualFinishAt(), action.getCompletionResult(),
                    action.getEvidenceFileId(), action.getSubmittedAt(), action.getCreatedAt(),
                    action.getUpdatedAt());
        }
    }

    public record VerificationVO(Long id, String verificationCode, Long planId, Long actionId,
            Integer verificationRound, String verificationType, String verificationResult,
            String verificationDescription, Long evidenceFileId, Long verifierId,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime verifiedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime nextVerificationAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static VerificationVO from(ScmSupplierImprovementVerification verification)
        {
            return new VerificationVO(verification.getId(), verification.getVerificationCode(),
                    verification.getPlanId(), verification.getActionId(),
                    verification.getVerificationRound(), verification.getVerificationType(),
                    verification.getVerificationResult(), verification.getVerificationDescription(),
                    verification.getEvidenceFileId(), verification.getVerifierId(),
                    verification.getVerifiedAt(), verification.getNextVerificationAt(),
                    verification.getCreatedAt());
        }
    }

    public record PlanDetailVO(PlanVO plan, List<ActionVO> actions,
            List<VerificationVO> verifications)
    {
    }
}
