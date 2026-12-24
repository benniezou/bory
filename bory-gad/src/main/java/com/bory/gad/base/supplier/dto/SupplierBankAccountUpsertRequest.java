package com.bory.gad.base.supplier.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/** 供应商银行账户新增/修改请求（账号明文只在请求中短暂存在，落库仅存密文与末四位）。 */
public class SupplierBankAccountUpsertRequest {

    private String accountName;

    private String bankName;

    private String bankBranch;

    private String bankAccountNo;

    private String bankCode;

    private String currency;

    private Integer isDefault;

    private String accountStatus;

    private String remark;

    public String getAccountName() { return accountName; }
    public void setAccountName(String accountName) { this.accountName = accountName; }
    public String getBankName() { return bankName; }
    public void setBankName(String bankName) { this.bankName = bankName; }
    public String getBankBranch() { return bankBranch; }
    public void setBankBranch(String bankBranch) { this.bankBranch = bankBranch; }
    /** 明文账号只写不读：任何序列化出口（响应、操作日志请求体）都不得带出原值。 */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    public String getBankAccountNo() { return bankAccountNo; }
    public void setBankAccountNo(String bankAccountNo) { this.bankAccountNo = bankAccountNo; }
    public String getBankCode() { return bankCode; }
    public void setBankCode(String bankCode) { this.bankCode = bankCode; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public Integer getIsDefault() { return isDefault; }
    public void setIsDefault(Integer isDefault) { this.isDefault = isDefault; }
    public String getAccountStatus() { return accountStatus; }
    public void setAccountStatus(String accountStatus) { this.accountStatus = accountStatus; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
