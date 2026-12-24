package com.bory.scm.supplier.bank.domain;

import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * SCM 供应商银行账户版本（表 scm_supplier_bank_account_version）。
 */
@TableName("scm_supplier_bank_account_version")
public class ScmSupplierBankAccountVersion implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private Long bankAccountId;
    private Integer versionNo;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long createdFromChangeId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String accountName;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String accountNoEncrypted;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String accountNoMasked;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String accountNoHmac;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String bankName;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String bankBranchName;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String currencyCode;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String accountUsage;
    private String versionStatus;
    private String verificationStatus;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime verificationCompletedAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime approvedAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime effectiveAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime expireAt;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String keyVersion;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getBankAccountId() { return bankAccountId; }
    public void setBankAccountId(Long bankAccountId) { this.bankAccountId = bankAccountId; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public Long getCreatedFromChangeId() { return createdFromChangeId; }
    public void setCreatedFromChangeId(Long createdFromChangeId) { this.createdFromChangeId = createdFromChangeId; }
    public String getAccountName() { return accountName; }
    public void setAccountName(String accountName) { this.accountName = accountName; }
    public String getAccountNoEncrypted() { return accountNoEncrypted; }
    public void setAccountNoEncrypted(String accountNoEncrypted) { this.accountNoEncrypted = accountNoEncrypted; }
    public String getAccountNoMasked() { return accountNoMasked; }
    public void setAccountNoMasked(String accountNoMasked) { this.accountNoMasked = accountNoMasked; }
    public String getAccountNoHmac() { return accountNoHmac; }
    public void setAccountNoHmac(String accountNoHmac) { this.accountNoHmac = accountNoHmac; }
    public String getBankName() { return bankName; }
    public void setBankName(String bankName) { this.bankName = bankName; }
    public String getBankBranchName() { return bankBranchName; }
    public void setBankBranchName(String bankBranchName) { this.bankBranchName = bankBranchName; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getAccountUsage() { return accountUsage; }
    public void setAccountUsage(String accountUsage) { this.accountUsage = accountUsage; }
    public String getVersionStatus() { return versionStatus; }
    public void setVersionStatus(String versionStatus) { this.versionStatus = versionStatus; }
    public String getVerificationStatus() { return verificationStatus; }
    public void setVerificationStatus(String verificationStatus) { this.verificationStatus = verificationStatus; }
    public LocalDateTime getVerificationCompletedAt() { return verificationCompletedAt; }
    public void setVerificationCompletedAt(LocalDateTime verificationCompletedAt) { this.verificationCompletedAt = verificationCompletedAt; }
    public LocalDateTime getApprovedAt() { return approvedAt; }
    public void setApprovedAt(LocalDateTime approvedAt) { this.approvedAt = approvedAt; }
    public LocalDateTime getEffectiveAt() { return effectiveAt; }
    public void setEffectiveAt(LocalDateTime effectiveAt) { this.effectiveAt = effectiveAt; }
    public LocalDateTime getExpireAt() { return expireAt; }
    public void setExpireAt(LocalDateTime expireAt) { this.expireAt = expireAt; }
    public String getKeyVersion() { return keyVersion; }
    public void setKeyVersion(String keyVersion) { this.keyVersion = keyVersion; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
