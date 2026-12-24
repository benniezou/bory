package com.bory.scm.supplier.management.dto;

import java.time.LocalDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public final class ScmSupplierManagementDtos
{
    private ScmSupplierManagementDtos()
    {
    }

    public static class LevelQuery
    {
        private Long supplierId;
        private String managementLevelCode;

        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
        public String getManagementLevelCode() { return managementLevelCode; }
        public void setManagementLevelCode(String managementLevelCode) { this.managementLevelCode = managementLevelCode; }
    }

    public static class TagQuery
    {
        private String keyword;
        private String tagCategory;
        private String status;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public String getTagCategory() { return tagCategory; }
        public void setTagCategory(String tagCategory) { this.tagCategory = tagCategory; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
    }

    public static class TagRelQuery
    {
        private Long supplierId;
        private Long tagId;
        private Integer isCurrent;

        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
        public Long getTagId() { return tagId; }
        public void setTagId(Long tagId) { this.tagId = tagId; }
        public Integer getIsCurrent() { return isCurrent; }
        public void setIsCurrent(Integer isCurrent) { this.isCurrent = isCurrent; }
    }

    public static class LevelChangeQuery
    {
        private Long supplierId;
        private String changeStatus;
        private String proposedLevelCode;

        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
        public String getChangeStatus() { return changeStatus; }
        public void setChangeStatus(String changeStatus) { this.changeStatus = changeStatus; }
        public String getProposedLevelCode() { return proposedLevelCode; }
        public void setProposedLevelCode(String proposedLevelCode) { this.proposedLevelCode = proposedLevelCode; }
    }

    public record TagCreateRequest(
            @NotBlank String tagCode,
            @NotBlank String tagName,
            @NotBlank String tagCategory,
            String description,
            String status,
            Integer sortOrder)
    {
    }

    public record TagAssignRequest(
            @NotNull Long supplierId,
            @NotNull Long tagId,
            LocalDateTime effectiveAt,
            LocalDateTime expireAt,
            String sourceType,
            Long sourceId,
            String remark)
    {
    }

    public record LevelChangeRequest(
            @NotNull Long supplierId,
            @NotBlank String proposedLevelCode,
            String recommendedLevelCode,
            Long performanceAssessmentId,
            Long riskAssessmentId,
            @NotBlank String changeReason,
            Integer approvalRequired)
    {
    }
}
