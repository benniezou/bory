package com.bory.scm.supplier.management.vo;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.scm.supplier.management.domain.ScmSupplierManagementLevel;
import com.bory.scm.supplier.management.domain.ScmSupplierManagementLevelChange;
import com.bory.scm.supplier.management.domain.ScmSupplierManagementTag;
import com.bory.scm.supplier.management.domain.ScmSupplierManagementTagRel;

public final class ScmSupplierManagementVOs
{
    private ScmSupplierManagementVOs()
    {
    }

    public record LevelVO(Long id, Long supplierId, String managementLevelCode,
            String recommendedLevelCode, String recommendationReason, String previousLevelCode,
            Long levelChangeId, @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expireAt, Long updatedBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updatedAt)
    {
        public static LevelVO from(ScmSupplierManagementLevel level)
        {
            return new LevelVO(level.getId(), level.getSupplierId(), level.getManagementLevelCode(),
                    level.getRecommendedLevelCode(), level.getRecommendationReason(),
                    level.getPreviousLevelCode(), level.getLevelChangeId(), level.getEffectiveAt(),
                    level.getExpireAt(), level.getUpdatedBy(), level.getUpdatedAt());
        }
    }

    public record TagVO(Long id, String tagCode, String tagName, String tagCategory,
            String description, String status, Integer sortOrder,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static TagVO from(ScmSupplierManagementTag tag)
        {
            return new TagVO(tag.getId(), tag.getTagCode(), tag.getTagName(), tag.getTagCategory(),
                    tag.getDescription(), tag.getStatus(), tag.getSortOrder(), tag.getCreatedAt());
        }
    }

    public record TagRelVO(Long id, Long supplierId, Long tagId, String tagCode, String tagName,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expireAt, Integer isCurrent,
            String sourceType, Long sourceId, Long assignedBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime assignedAt, String remark)
    {
        public static TagRelVO from(ScmSupplierManagementTagRel rel, ScmSupplierManagementTag tag)
        {
            return new TagRelVO(rel.getId(), rel.getSupplierId(), rel.getTagId(),
                    tag == null ? null : tag.getTagCode(), tag == null ? null : tag.getTagName(),
                    rel.getEffectiveAt(), rel.getExpireAt(), rel.getIsCurrent(), rel.getSourceType(),
                    rel.getSourceId(), rel.getAssignedBy(), rel.getAssignedAt(), rel.getRemark());
        }
    }

    public record LevelChangeVO(Long id, String changeCode, Long supplierId, String previousLevelCode,
            String recommendedLevelCode, String proposedLevelCode, Long performanceAssessmentId,
            Long riskAssessmentId, String changeReason, String changeStatus, Integer approvalRequired,
            Long applicantId, Long reviewedBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime reviewedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static LevelChangeVO from(ScmSupplierManagementLevelChange change)
        {
            return new LevelChangeVO(change.getId(), change.getChangeCode(), change.getSupplierId(),
                    change.getPreviousLevelCode(), change.getRecommendedLevelCode(),
                    change.getProposedLevelCode(), change.getPerformanceAssessmentId(),
                    change.getRiskAssessmentId(), change.getChangeReason(), change.getChangeStatus(),
                    change.getApprovalRequired(), change.getApplicantId(), change.getReviewedBy(),
                    change.getReviewedAt(), change.getEffectiveAt(), change.getCreatedAt());
        }
    }
}
