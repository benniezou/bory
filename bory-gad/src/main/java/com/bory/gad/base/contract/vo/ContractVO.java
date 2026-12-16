package com.bory.gad.base.contract.vo;

import java.util.List;

/** 行政合同视图：ID 字符串、金额字符串小数，动作由服务端 availableActions 给出。 */
public class ContractVO {

    private String id;

    private String companyId;

    private String contractCode;

    private String contractName;

    private String contractType;

    private String providerId;

    private String supplierId;

    private String signDate;

    private String startDate;

    private String endDate;

    private String currencyCode;

    private String contractAmount;

    private String taxRate;

    private String responsibleDeptId;

    private String responsibleUserId;

    private Integer renewalFlag;

    private Integer reminderDays;

    private String status;

    private String contractSummary;

    private String terminationReason;

    private String terminatedAt;

    private String remark;

    private String createdBy;

    private String createdAt;

    private String updatedBy;

    private String updatedAt;

    private List<ContractVersionVO> versions;

    private List<String> availableActions;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getContractCode() { return contractCode; }
    public void setContractCode(String contractCode) { this.contractCode = contractCode; }
    public String getContractName() { return contractName; }
    public void setContractName(String contractName) { this.contractName = contractName; }
    public String getContractType() { return contractType; }
    public void setContractType(String contractType) { this.contractType = contractType; }
    public String getProviderId() { return providerId; }
    public void setProviderId(String providerId) { this.providerId = providerId; }
    public String getSupplierId() { return supplierId; }
    public void setSupplierId(String supplierId) { this.supplierId = supplierId; }
    public String getSignDate() { return signDate; }
    public void setSignDate(String signDate) { this.signDate = signDate; }
    public String getStartDate() { return startDate; }
    public void setStartDate(String startDate) { this.startDate = startDate; }
    public String getEndDate() { return endDate; }
    public void setEndDate(String endDate) { this.endDate = endDate; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getContractAmount() { return contractAmount; }
    public void setContractAmount(String contractAmount) { this.contractAmount = contractAmount; }
    public String getTaxRate() { return taxRate; }
    public void setTaxRate(String taxRate) { this.taxRate = taxRate; }
    public String getResponsibleDeptId() { return responsibleDeptId; }
    public void setResponsibleDeptId(String responsibleDeptId) { this.responsibleDeptId = responsibleDeptId; }
    public String getResponsibleUserId() { return responsibleUserId; }
    public void setResponsibleUserId(String responsibleUserId) { this.responsibleUserId = responsibleUserId; }
    public Integer getRenewalFlag() { return renewalFlag; }
    public void setRenewalFlag(Integer renewalFlag) { this.renewalFlag = renewalFlag; }
    public Integer getReminderDays() { return reminderDays; }
    public void setReminderDays(Integer reminderDays) { this.reminderDays = reminderDays; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getContractSummary() { return contractSummary; }
    public void setContractSummary(String contractSummary) { this.contractSummary = contractSummary; }
    public String getTerminationReason() { return terminationReason; }
    public void setTerminationReason(String terminationReason) { this.terminationReason = terminationReason; }
    public String getTerminatedAt() { return terminatedAt; }
    public void setTerminatedAt(String terminatedAt) { this.terminatedAt = terminatedAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public List<ContractVersionVO> getVersions() { return versions; }
    public void setVersions(List<ContractVersionVO> versions) { this.versions = versions; }
    public List<String> getAvailableActions() { return availableActions; }
    public void setAvailableActions(List<String> availableActions) { this.availableActions = availableActions; }
}
