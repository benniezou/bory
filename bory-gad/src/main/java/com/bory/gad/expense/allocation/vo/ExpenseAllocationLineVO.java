package com.bory.gad.expense.allocation.vo;

/** 费用分摊明细出参。 */
public class ExpenseAllocationLineVO {

    private String id;
    private String allocationId;
    private Integer lineNo;
    private String targetCompanyId;
    private String targetDepartmentId;
    private String targetCostCenter;
    private String targetProjectCode;
    private String allocationRatio;
    private String allocationBasisValue;
    private String allocatedAmount;
    private String currencyCode;
    private String lineRemark;
    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getAllocationId() { return allocationId; }
    public void setAllocationId(String allocationId) { this.allocationId = allocationId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public String getTargetCompanyId() { return targetCompanyId; }
    public void setTargetCompanyId(String targetCompanyId) { this.targetCompanyId = targetCompanyId; }
    public String getTargetDepartmentId() { return targetDepartmentId; }
    public void setTargetDepartmentId(String targetDepartmentId) { this.targetDepartmentId = targetDepartmentId; }
    public String getTargetCostCenter() { return targetCostCenter; }
    public void setTargetCostCenter(String targetCostCenter) { this.targetCostCenter = targetCostCenter; }
    public String getTargetProjectCode() { return targetProjectCode; }
    public void setTargetProjectCode(String targetProjectCode) { this.targetProjectCode = targetProjectCode; }
    public String getAllocationRatio() { return allocationRatio; }
    public void setAllocationRatio(String allocationRatio) { this.allocationRatio = allocationRatio; }
    public String getAllocationBasisValue() { return allocationBasisValue; }
    public void setAllocationBasisValue(String allocationBasisValue) { this.allocationBasisValue = allocationBasisValue; }
    public String getAllocatedAmount() { return allocatedAmount; }
    public void setAllocatedAmount(String allocatedAmount) { this.allocatedAmount = allocatedAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getLineRemark() { return lineRemark; }
    public void setLineRemark(String lineRemark) { this.lineRemark = lineRemark; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
