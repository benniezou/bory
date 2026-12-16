package com.bory.gad.base.contract.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 行政合同新建/修改请求：合同编号、状态、审计列由服务端写入。 */
public class ContractUpsertRequest {

    private Long id;

    private Long companyId;

    private String contractName;

    private String contractType;

    private Long providerId;

    private Long supplierId;

    private LocalDate signDate;

    private LocalDate startDate;

    private LocalDate endDate;

    private String currencyCode;

    private BigDecimal contractAmount;

    private BigDecimal taxRate;

    private Long responsibleDeptId;

    private Long responsibleUserId;

    private Integer renewalFlag;

    private Integer reminderDays;

    private String contractSummary;

    private String remark;

    /** 修改时必填：变更原因（写入 AMEND 版本记录）。 */
    private String changeReason;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getContractName() { return contractName; }
    public void setContractName(String contractName) { this.contractName = contractName; }
    public String getContractType() { return contractType; }
    public void setContractType(String contractType) { this.contractType = contractType; }
    public Long getProviderId() { return providerId; }
    public void setProviderId(Long providerId) { this.providerId = providerId; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public LocalDate getSignDate() { return signDate; }
    public void setSignDate(LocalDate signDate) { this.signDate = signDate; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public BigDecimal getContractAmount() { return contractAmount; }
    public void setContractAmount(BigDecimal contractAmount) { this.contractAmount = contractAmount; }
    public BigDecimal getTaxRate() { return taxRate; }
    public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }
    public Long getResponsibleDeptId() { return responsibleDeptId; }
    public void setResponsibleDeptId(Long responsibleDeptId) { this.responsibleDeptId = responsibleDeptId; }
    public Long getResponsibleUserId() { return responsibleUserId; }
    public void setResponsibleUserId(Long responsibleUserId) { this.responsibleUserId = responsibleUserId; }
    public Integer getRenewalFlag() { return renewalFlag; }
    public void setRenewalFlag(Integer renewalFlag) { this.renewalFlag = renewalFlag; }
    public Integer getReminderDays() { return reminderDays; }
    public void setReminderDays(Integer reminderDays) { this.reminderDays = reminderDays; }
    public String getContractSummary() { return contractSummary; }
    public void setContractSummary(String contractSummary) { this.contractSummary = contractSummary; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
