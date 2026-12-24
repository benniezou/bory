package com.bory.scm.supplier.improvement.dto;

import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

public final class ScmSupplierImprovementDtos
{
    private ScmSupplierImprovementDtos()
    {
    }

    public static class PlanQuery
    {
        private String keyword;
        private Long supplierId;
        private String improvementType;
        private String sourceType;
        private String priority;
        private String planStatus;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
        public String getImprovementType() { return improvementType; }
        public void setImprovementType(String improvementType) { this.improvementType = improvementType; }
        public String getSourceType() { return sourceType; }
        public void setSourceType(String sourceType) { this.sourceType = sourceType; }
        public String getPriority() { return priority; }
        public void setPriority(String priority) { this.priority = priority; }
        public String getPlanStatus() { return planStatus; }
        public void setPlanStatus(String planStatus) { this.planStatus = planStatus; }
    }

    public record PlanCreateRequest(
            Long supplierId,
            @NotBlank String planName,
            @NotBlank String improvementType,
            @NotBlank String sourceType,
            Long sourceId,
            String sourceReferenceNo,
            String priority,
            @NotBlank String planDescription,
            String expectedResult,
            Long responsibleSupplierContactId,
            Long internalOwnerId,
            LocalDateTime plannedStartAt,
            LocalDateTime plannedFinishAt)
    {
    }

    public record ActionCreateRequest(
            @NotBlank String actionTitle,
            @NotBlank String actionDescription,
            @NotBlank String responsibleType,
            @NotBlank String responsibleId,
            LocalDateTime plannedStartAt,
            LocalDateTime plannedFinishAt)
    {
    }

    public record ActionSubmitRequest(
            @NotBlank String completionResult,
            Long evidenceFileId)
    {
    }

    public record VerificationCreateRequest(
            Long actionId,
            @NotBlank String verificationType,
            @NotBlank String verificationResult,
            String verificationDescription,
            Long evidenceFileId,
            LocalDateTime nextVerificationAt)
    {
    }
}
