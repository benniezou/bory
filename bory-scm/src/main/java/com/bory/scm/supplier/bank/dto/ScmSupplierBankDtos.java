package com.bory.scm.supplier.bank.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * SCM G06 供应商银行账户请求对象。
 */
public final class ScmSupplierBankDtos
{
    private ScmSupplierBankDtos()
    {
    }

    public static class AccountQuery
    {
        private String keyword;
        private Long supplierId;
        private String accountStatus;
        private String currencyCode;
        private String accountUsage;
        private Integer isPrimary;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
        public String getAccountStatus() { return accountStatus; }
        public void setAccountStatus(String accountStatus) { this.accountStatus = accountStatus; }
        public String getCurrencyCode() { return currencyCode; }
        public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
        public String getAccountUsage() { return accountUsage; }
        public void setAccountUsage(String accountUsage) { this.accountUsage = accountUsage; }
        public Integer getIsPrimary() { return isPrimary; }
        public void setIsPrimary(Integer isPrimary) { this.isPrimary = isPrimary; }
    }

    public static class ChangeQuery
    {
        private String keyword;
        private Long supplierId;
        private Long bankAccountId;
        private String changeType;
        private String changeStatus;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
        public Long getBankAccountId() { return bankAccountId; }
        public void setBankAccountId(Long bankAccountId) { this.bankAccountId = bankAccountId; }
        public String getChangeType() { return changeType; }
        public void setChangeType(String changeType) { this.changeType = changeType; }
        public String getChangeStatus() { return changeStatus; }
        public void setChangeStatus(String changeStatus) { this.changeStatus = changeStatus; }
    }

    public record AccountPayload(
            @NotBlank @Size(max = 200) String accountName,
            @NotBlank @Size(max = 80) String accountNo,
            @NotBlank String accountType,
            @NotBlank String accountUsage,
            @NotBlank @Size(max = 3) String currencyCode,
            @NotBlank @Size(max = 128) String bankName,
            @Size(max = 200) String bankBranchName,
            @NotBlank @Size(max = 2) String bankCountryCode)
    {
    }

    public record ChangeSaveRequest(
            @NotNull Long supplierId,
            Long bankAccountId,
            @NotBlank String changeType,
            @NotBlank @Size(max = 1000) String changeReason,
            @Valid AccountPayload account)
    {
    }

    public record ChangeActionRequest(@Size(max = 1000) String reason)
    {
    }

    public record ChangeReviewRequest(
            @NotBlank String reviewResult,
            @Size(max = 1000) String reviewComment)
    {
    }
}
