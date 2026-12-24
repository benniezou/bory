package com.bory.scm.supplier.qualification.vo;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.bory.scm.supplier.qualification.domain.ScmSupplierQualification;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualificationReview;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualificationRule;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualificationRuleScope;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualificationScope;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualificationType;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualificationVersion;
import com.bory.scm.supplier.qualification.support.ScmSupplierQualificationSnapshots.ScopeSnapshot;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * SCM G07 供应商资质域响应对象。
 */
public final class ScmSupplierQualificationVOs
{
    private ScmSupplierQualificationVOs()
    {
    }

    public record TypeVO(
            Long id,
            String qualificationTypeCode,
            String qualificationTypeName,
            String qualificationCategory,
            String ownerType,
            String description,
            Integer requiredReview,
            Integer expiryRequired,
            Integer defaultWarningDays,
            String defaultExpiryAction,
            String status,
            Integer sortOrder,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updatedAt)
    {
        public static TypeVO from(ScmSupplierQualificationType type)
        {
            return new TypeVO(type.getId(), type.getQualificationTypeCode(), type.getQualificationTypeName(),
                    type.getQualificationCategory(), type.getOwnerType(), type.getDescription(),
                    type.getRequiredReview(), type.getExpiryRequired(), type.getDefaultWarningDays(),
                    type.getDefaultExpiryAction(), type.getStatus(), type.getSortOrder(),
                    type.getCreatedAt(), type.getUpdatedAt());
        }
    }

    public record RuleVO(
            Long id,
            String ruleCode,
            String ruleName,
            Integer versionNo,
            String ruleStatus,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expireAt,
            Integer priority,
            String description,
            Long createdBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static RuleVO from(ScmSupplierQualificationRule rule)
        {
            return new RuleVO(rule.getId(), rule.getRuleCode(), rule.getRuleName(), rule.getVersionNo(),
                    rule.getRuleStatus(), rule.getEffectiveAt(), rule.getExpireAt(), rule.getPriority(),
                    rule.getDescription(), rule.getCreatedBy(), rule.getCreatedAt());
        }
    }

    public record RuleScopeVO(
            Long id,
            Long ruleId,
            String categoryDimension,
            Long categoryId,
            String businessScopeCode,
            Long materialCategoryId,
            String riskLevel,
            Long qualificationTypeId,
            String ownerType,
            Integer requiredFlag,
            Integer warningDays,
            String expiryAction,
            Integer isExclude,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static RuleScopeVO from(ScmSupplierQualificationRuleScope scope)
        {
            return new RuleScopeVO(scope.getId(), scope.getRuleId(), scope.getCategoryDimension(),
                    scope.getCategoryId(), scope.getBusinessScopeCode(), scope.getMaterialCategoryId(),
                    scope.getRiskLevel(), scope.getQualificationTypeId(), scope.getOwnerType(),
                    scope.getRequiredFlag(), scope.getWarningDays(), scope.getExpiryAction(),
                    scope.getIsExclude(), scope.getCreatedAt());
        }
    }

    public record RuleDetailVO(RuleVO rule, List<RuleScopeVO> scopes)
    {
    }

    public record QualificationVO(
            Long id,
            String qualificationCode,
            String ownerType,
            Long ownerId,
            Long qualificationTypeId,
            String qualificationName,
            String certificateNo,
            String issuingAuthority,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate issueDate,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime firstSubmitAt,
            Long currentVersionId,
            String qualificationStatus,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updatedAt)
    {
        public static QualificationVO from(ScmSupplierQualification qualification)
        {
            return new QualificationVO(qualification.getId(), qualification.getQualificationCode(),
                    qualification.getOwnerType(), qualification.getOwnerId(),
                    qualification.getQualificationTypeId(), qualification.getQualificationName(),
                    qualification.getCertificateNo(), qualification.getIssuingAuthority(),
                    qualification.getIssueDate(), qualification.getFirstSubmitAt(),
                    qualification.getCurrentVersionId(), qualification.getQualificationStatus(),
                    qualification.getCreatedAt(), qualification.getUpdatedAt());
        }
    }

    public record ScopeVO(
            Long id,
            Long qualificationId,
            String scopeType,
            Long materialCategoryId,
            Long materialId,
            String businessScopeCode,
            Long sourceSiteId,
            String scopeStatus,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expireAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static ScopeVO from(ScmSupplierQualificationScope scope)
        {
            return new ScopeVO(scope.getId(), scope.getQualificationId(), scope.getScopeType(),
                    scope.getMaterialCategoryId(), scope.getMaterialId(), scope.getBusinessScopeCode(),
                    scope.getSourceSiteId(), scope.getScopeStatus(), scope.getEffectiveAt(),
                    scope.getExpireAt(), scope.getCreatedAt());
        }
    }

    public record VersionScopeVO(
            String scopeType,
            Long materialCategoryId,
            Long materialId,
            String businessScopeCode,
            Long sourceSiteId)
    {
        public static VersionScopeVO from(ScopeSnapshot scope)
        {
            return new VersionScopeVO(scope.scopeType(), scope.materialCategoryId(), scope.materialId(),
                    scope.businessScopeCode(), scope.sourceSiteId());
        }
    }

    public record VersionVO(
            Long id,
            Long qualificationId,
            Integer versionNo,
            String certificateNo,
            String issuingAuthority,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate issueDate,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate effectiveDate,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate expireDate,
            Long fileId,
            String qualificationSnapshot,
            Integer snapshotSchemaVersion,
            String snapshotDigest,
            String reviewStatus,
            String versionStatus,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime submittedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            Long createdBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt,
            List<VersionScopeVO> scopes)
    {
        public static VersionVO from(ScmSupplierQualificationVersion version, List<VersionScopeVO> scopes)
        {
            return new VersionVO(version.getId(), version.getQualificationId(), version.getVersionNo(),
                    version.getCertificateNo(), version.getIssuingAuthority(), version.getIssueDate(),
                    version.getEffectiveDate(), version.getExpireDate(), version.getFileId(),
                    version.getQualificationSnapshot(), version.getSnapshotSchemaVersion(),
                    version.getSnapshotDigest(), version.getReviewStatus(), version.getVersionStatus(),
                    version.getSubmittedAt(), version.getEffectiveAt(), version.getCreatedBy(),
                    version.getCreatedAt(), scopes == null ? List.of() : scopes);
        }
    }

    public record QualificationDetailVO(
            QualificationVO qualification,
            VersionVO currentVersion,
            List<ScopeVO> scopes)
    {
    }

    public record ReviewVO(
            Long id,
            Long qualificationId,
            Long qualificationVersionId,
            Integer reviewRound,
            Long reviewerId,
            String reviewResult,
            String reviewComment,
            String rejectedReason,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime reviewedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static ReviewVO from(ScmSupplierQualificationReview review)
        {
            return new ReviewVO(review.getId(), review.getQualificationId(),
                    review.getQualificationVersionId(), review.getReviewRound(), review.getReviewerId(),
                    review.getReviewResult(), review.getReviewComment(), review.getRejectedReason(),
                    review.getReviewedAt(), review.getCreatedAt());
        }
    }
}
