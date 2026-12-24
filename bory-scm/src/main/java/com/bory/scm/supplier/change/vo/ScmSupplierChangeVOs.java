package com.bory.scm.supplier.change.vo;

import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.scm.supplier.change.domain.ScmSupplierChange;
import com.bory.scm.supplier.change.domain.ScmSupplierChangeItem;
import com.bory.scm.supplier.change.domain.ScmSupplierChangeReview;
import com.bory.scm.supplier.change.support.ScmSupplierChangeValues;

/**
 * SCM G05 供应商档案变更响应对象。
 */
public final class ScmSupplierChangeVOs
{
    private ScmSupplierChangeVOs()
    {
    }

    public record ChangeItemVO(
            Long id,
            String fieldPath,
            String oldValue,
            String newValue,
            String changeCategory,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static ChangeItemVO from(ScmSupplierChangeItem e)
        {
            if (e == null)
            {
                return null;
            }
            return new ChangeItemVO(e.getId(), e.getFieldPath(),
                    ScmSupplierChangeValues.plainText(e.getOldValue()),
                    ScmSupplierChangeValues.plainText(e.getNewValue()),
                    e.getChangeCategory(), e.getCreatedAt());
        }
    }

    public record ChangeVO(
            Long id,
            String changeCode,
            Long supplierId,
            String changeType,
            String changeStatus,
            Integer baseProfileVersion,
            Long appliedProfileVersionId,
            String changeReason,
            Long applicantId,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime submittedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime approvedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime appliedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updatedAt,
            List<ChangeItemVO> items)
    {
        public static ChangeVO from(ScmSupplierChange e, List<ScmSupplierChangeItem> items)
        {
            if (e == null)
            {
                return null;
            }
            List<ChangeItemVO> itemVOs = items == null ? List.of()
                    : items.stream().map(ChangeItemVO::from).toList();
            return new ChangeVO(e.getId(), e.getChangeCode(), e.getSupplierId(), e.getChangeType(),
                    e.getChangeStatus(), e.getBaseProfileVersion(), e.getAppliedProfileVersionId(),
                    e.getChangeReason(), e.getApplicantId(), e.getSubmittedAt(), e.getApprovedAt(),
                    e.getAppliedAt(), e.getCreatedAt(), e.getUpdatedAt(), itemVOs);
        }
    }

    public record ReviewVO(
            Long id,
            Long changeId,
            Integer reviewRound,
            Long reviewerId,
            String reviewResult,
            String reviewComment,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime reviewedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static ReviewVO from(ScmSupplierChangeReview e)
        {
            if (e == null)
            {
                return null;
            }
            return new ReviewVO(e.getId(), e.getChangeId(), e.getReviewRound(), e.getReviewerId(),
                    e.getReviewResult(), e.getReviewComment(), e.getReviewedAt(), e.getCreatedAt());
        }
    }
}
