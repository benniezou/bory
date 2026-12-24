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
 * SCM 供应商银行账户主表（表 scm_supplier_bank_account）。
 */
@TableName("scm_supplier_bank_account")
public class ScmSupplierBankAccount implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private Long supplierId;
    private String accountCode;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String accountName;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String accountType;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String accountUsage;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String currencyCode;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String bankName;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String bankBranchName;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String bankCountryCode;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long currentVersionId;
    private String accountStatus;
    private Integer isPrimary;
    private Integer version;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public String getAccountCode() { return accountCode; }
    public void setAccountCode(String accountCode) { this.accountCode = accountCode; }
    public String getAccountName() { return accountName; }
    public void setAccountName(String accountName) { this.accountName = accountName; }
    public String getAccountType() { return accountType; }
    public void setAccountType(String accountType) { this.accountType = accountType; }
    public String getAccountUsage() { return accountUsage; }
    public void setAccountUsage(String accountUsage) { this.accountUsage = accountUsage; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getBankName() { return bankName; }
    public void setBankName(String bankName) { this.bankName = bankName; }
    public String getBankBranchName() { return bankBranchName; }
    public void setBankBranchName(String bankBranchName) { this.bankBranchName = bankBranchName; }
    public String getBankCountryCode() { return bankCountryCode; }
    public void setBankCountryCode(String bankCountryCode) { this.bankCountryCode = bankCountryCode; }
    public Long getCurrentVersionId() { return currentVersionId; }
    public void setCurrentVersionId(Long currentVersionId) { this.currentVersionId = currentVersionId; }
    public String getAccountStatus() { return accountStatus; }
    public void setAccountStatus(String accountStatus) { this.accountStatus = accountStatus; }
    public Integer getIsPrimary() { return isPrimary; }
    public void setIsPrimary(Integer isPrimary) { this.isPrimary = isPrimary; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
