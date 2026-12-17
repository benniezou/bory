package com.bory.gad.expense.allocation.vo;

/** 费用分摊单出参。 */
public class ExpenseAllocationVO {

    private String id;
    private String companyId;
    private String allocationNo;
    private String sourceExpenseId;
    private String ruleId;
    private Integer ruleVersion;
    private String allocationDate;
    private String currencyCode;
    private String totalAmount;
    private String allocatedAmount;
    private String remainingAmount;
    private String allocationStatus;
    private String allocationRemark;
    private String confirmedBy;
    private String confirmedAt;
    private String createdBy;
    private String createdAt;
    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getAllocationNo() { return allocationNo; }
    public void setAllocationNo(String allocationNo) { this.allocationNo = allocationNo; }
    public String getSourceExpenseId() { return sourceExpenseId; }
    public void setSourceExpenseId(String sourceExpenseId) { this.sourceExpenseId = sourceExpenseId; }
    public String getRuleId() { return ruleId; }
    public void setRuleId(String ruleId) { this.ruleId = ruleId; }
    public Integer getRuleVersion() { return ruleVersion; }
    public void setRuleVersion(Integer ruleVersion) { this.ruleVersion = ruleVersion; }
    public String getAllocationDate() { return allocationDate; }
    public void setAllocationDate(String allocationDate) { this.allocationDate = allocationDate; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getTotalAmount() { return totalAmount; }
    public void setTotalAmount(String totalAmount) { this.totalAmount = totalAmount; }
    public String getAllocatedAmount() { return allocatedAmount; }
    public void setAllocatedAmount(String allocatedAmount) { this.allocatedAmount = allocatedAmount; }
    public String getRemainingAmount() { return remainingAmount; }
    public void setRemainingAmount(String remainingAmount) { this.remainingAmount = remainingAmount; }
    public String getAllocationStatus() { return allocationStatus; }
    public void setAllocationStatus(String allocationStatus) { this.allocationStatus = allocationStatus; }
    public String getAllocationRemark() { return allocationRemark; }
    public void setAllocationRemark(String allocationRemark) { this.allocationRemark = allocationRemark; }
    public String getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(String confirmedBy) { this.confirmedBy = confirmedBy; }
    public String getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(String confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
