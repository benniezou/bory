package com.bory.scm.supplier.admission.vo;

import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.scm.supplier.admission.domain.ScmSupplierAdmissionReview;
import com.bory.scm.supplier.admission.domain.ScmSupplierAdmissionRule;
import com.bory.scm.supplier.admission.domain.ScmSupplierAdmissionRuleScope;
import com.bory.scm.supplier.admission.domain.ScmSupplierAdmissionRuleStep;
import com.bory.scm.supplier.admission.domain.ScmSupplierAdmission;

/**
 * SCM G04 供应商准入域响应对象。
 */
public final class ScmSupplierAdmissionVOs
{
    private ScmSupplierAdmissionVOs()
    {
    }

    public record AdmissionVO(
            Long id,
            String admissionCode,
            Long supplierId,
            String applicantType,
            String applicantId,
            Long applicantSupplierId,
            String proposedSupplierName,
            String proposedSupplierData,
            Boolean hasRegistrationNo,
            String admissionStatus,
            Long ruleId,
            Integer ruleVersionNo,
            String ruleSnapshot,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime submittedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime admissionResultAt,
            Long createdSupplierId,
            Long createdProfileVersionId,
            String remark,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updatedAt)
    {
        public static AdmissionVO from(ScmSupplierAdmission e, String sanitizedProposedData,
                boolean hasRegistrationNo)
        {
            if (e == null)
            {
                return null;
            }
            return new AdmissionVO(e.getId(), e.getAdmissionCode(), e.getSupplierId(),
                    e.getApplicantType(), e.getApplicantId(), e.getApplicantSupplierId(),
                    e.getProposedSupplierName(), sanitizedProposedData, hasRegistrationNo,
                    e.getAdmissionStatus(), e.getRuleId(), e.getRuleVersionNo(), e.getRuleSnapshot(),
                    e.getSubmittedAt(), e.getAdmissionResultAt(), e.getCreatedSupplierId(),
                    e.getCreatedProfileVersionId(), e.getRemark(), e.getCreatedAt(), e.getUpdatedAt());
        }
    }

    public record ReviewVO(
            Long id,
            Long admissionId,
            Integer stepNo,
            Integer reviewRound,
            Long reviewerId,
            String reviewResult,
            String reviewComment,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime reviewedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static ReviewVO from(ScmSupplierAdmissionReview e)
        {
            if (e == null)
            {
                return null;
            }
            return new ReviewVO(e.getId(), e.getAdmissionId(), e.getStepNo(), e.getReviewRound(),
                    e.getReviewerId(), e.getReviewResult(), e.getReviewComment(),
                    e.getReviewedAt(), e.getCreatedAt());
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
            Integer maxReviewLevel,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static RuleVO from(ScmSupplierAdmissionRule e)
        {
            if (e == null)
            {
                return null;
            }
            return new RuleVO(e.getId(), e.getRuleCode(), e.getRuleName(), e.getVersionNo(),
                    e.getRuleStatus(), e.getEffectiveAt(), e.getExpireAt(), e.getMaxReviewLevel(),
                    e.getCreatedAt());
        }
    }

    public record RuleScopeVO(
            Long id,
            Long ruleId,
            String categoryDimension,
            Long categoryId,
            String businessScopeCode,
            Long materialCategoryId,
            Integer isExclude,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static RuleScopeVO from(ScmSupplierAdmissionRuleScope e)
        {
            if (e == null)
            {
                return null;
            }
            return new RuleScopeVO(e.getId(), e.getRuleId(), e.getCategoryDimension(), e.getCategoryId(),
                    e.getBusinessScopeCode(), e.getMaterialCategoryId(), e.getIsExclude(), e.getCreatedAt());
        }
    }

    public record RuleStepVO(
            Long id,
            Long ruleId,
            Integer stepNo,
            Long departmentId,
            String permissionCode,
            Integer requiredFlag,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static RuleStepVO from(ScmSupplierAdmissionRuleStep e)
        {
            if (e == null)
            {
                return null;
            }
            return new RuleStepVO(e.getId(), e.getRuleId(), e.getStepNo(), e.getDepartmentId(),
                    e.getPermissionCode(), e.getRequiredFlag(), e.getCreatedAt());
        }
    }

    public record RuleDetailVO(
            RuleVO rule,
            List<RuleScopeVO> scopes,
            List<RuleStepVO> steps)
    {
    }
}
