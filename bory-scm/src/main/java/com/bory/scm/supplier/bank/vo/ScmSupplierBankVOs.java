package com.bory.scm.supplier.bank.vo;

import java.time.LocalDateTime;

import com.bory.scm.supplier.bank.domain.ScmSupplierBankAccount;
import com.bory.scm.supplier.bank.domain.ScmSupplierBankAccountVersion;
import com.bory.scm.supplier.bank.domain.ScmSupplierBankChange;
import com.bory.scm.supplier.bank.domain.ScmSupplierBankChangeReview;

/**
 * SCM G06 供应商银行账户响应对象，仅暴露脱敏账号信息。
 */
public final class ScmSupplierBankVOs
{
    private ScmSupplierBankVOs()
    {
    }

    public record AccountVO(
            Long id,
            Long supplierId,
            String accountCode,
            String accountName,
            String accountType,
            String accountUsage,
            String currencyCode,
            String bankName,
            String bankBranchName,
            String bankCountryCode,
            Long currentVersionId,
            String accountStatus,
            Integer isPrimary,
            Integer version,
            String accountNoMasked,
            String verificationStatus,
            LocalDateTime createdAt,
            LocalDateTime updatedAt)
    {
        public static AccountVO from(ScmSupplierBankAccount account, ScmSupplierBankAccountVersion current)
        {
            return new AccountVO(
                    account.getId(),
                    account.getSupplierId(),
                    account.getAccountCode(),
                    account.getAccountName(),
                    account.getAccountType(),
                    account.getAccountUsage(),
                    account.getCurrencyCode(),
                    account.getBankName(),
                    account.getBankBranchName(),
                    account.getBankCountryCode(),
                    account.getCurrentVersionId(),
                    account.getAccountStatus(),
                    account.getIsPrimary(),
                    account.getVersion(),
                    current == null ? null : current.getAccountNoMasked(),
                    current == null ? null : current.getVerificationStatus(),
                    account.getCreatedAt(),
                    account.getUpdatedAt());
        }
    }

    public record AccountVersionVO(
            Long id,
            Long bankAccountId,
            Integer versionNo,
            Long createdFromChangeId,
            String accountName,
            String accountNoMasked,
            String bankName,
            String bankBranchName,
            String currencyCode,
            String accountUsage,
            String versionStatus,
            String verificationStatus,
            LocalDateTime verificationCompletedAt,
            LocalDateTime approvedAt,
            LocalDateTime effectiveAt,
            LocalDateTime expireAt,
            String keyVersion,
            LocalDateTime createdAt)
    {
        public static AccountVersionVO from(ScmSupplierBankAccountVersion version)
        {
            return new AccountVersionVO(
                    version.getId(),
                    version.getBankAccountId(),
                    version.getVersionNo(),
                    version.getCreatedFromChangeId(),
                    version.getAccountName(),
                    version.getAccountNoMasked(),
                    version.getBankName(),
                    version.getBankBranchName(),
                    version.getCurrencyCode(),
                    version.getAccountUsage(),
                    version.getVersionStatus(),
                    version.getVerificationStatus(),
                    version.getVerificationCompletedAt(),
                    version.getApprovedAt(),
                    version.getEffectiveAt(),
                    version.getExpireAt(),
                    version.getKeyVersion(),
                    version.getCreatedAt());
        }
    }

    public record ChangeVO(
            Long id,
            String changeCode,
            Long supplierId,
            Long bankAccountId,
            String changeType,
            Long proposedAccountVersionId,
            String changeStatus,
            Long applicantId,
            String changeReason,
            LocalDateTime submittedAt,
            LocalDateTime approvedAt,
            LocalDateTime effectiveAt,
            LocalDateTime createdAt,
            AccountVersionVO proposedVersion)
    {
        public static ChangeVO from(ScmSupplierBankChange change, ScmSupplierBankAccountVersion proposedVersion)
        {
            return new ChangeVO(
                    change.getId(),
                    change.getChangeCode(),
                    change.getSupplierId(),
                    change.getBankAccountId(),
                    change.getChangeType(),
                    change.getProposedAccountVersionId(),
                    change.getChangeStatus(),
                    change.getApplicantId(),
                    change.getChangeReason(),
                    change.getSubmittedAt(),
                    change.getApprovedAt(),
                    change.getEffectiveAt(),
                    change.getCreatedAt(),
                    proposedVersion == null ? null : AccountVersionVO.from(proposedVersion));
        }
    }

    public record ReviewVO(
            Long id,
            Long bankChangeId,
            Long reviewerId,
            String reviewResult,
            String reviewComment,
            LocalDateTime reviewedAt,
            LocalDateTime createdAt)
    {
        public static ReviewVO from(ScmSupplierBankChangeReview review)
        {
            return new ReviewVO(
                    review.getId(),
                    review.getBankChangeId(),
                    review.getReviewerId(),
                    review.getReviewResult(),
                    review.getReviewComment(),
                    review.getReviewedAt(),
                    review.getCreatedAt());
        }
    }
}
