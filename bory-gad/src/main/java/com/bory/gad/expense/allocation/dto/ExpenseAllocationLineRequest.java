package com.bory.gad.expense.allocation.dto;

import java.math.BigDecimal;

/** 费用分摊明细新增/修改请求。 */
public class ExpenseAllocationLineRequest {

    private Long companyId;
    private Long allocationId;
    private Integer lineNo;
    private Long targetCompanyId;
    private Long targetDepartmentId;
    private String targetCostCenter;
    private String targetProjectCode;
    private BigDecimal allocationRatio;
    private BigDecimal allocationBasisValue;
    private BigDecimal allocatedAmount;
    private String currencyCode;
    private String lineRemark;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getAllocationId() { return allocationId; }
    public void setAllocationId(Long allocationId) { this.allocationId = allocationId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public Long getTargetCompanyId() { return targetCompanyId; }
    public void setTargetCompanyId(Long targetCompanyId) { this.targetCompanyId = targetCompanyId; }
    public Long getTargetDepartmentId() { return targetDepartmentId; }
    public void setTargetDepartmentId(Long targetDepartmentId) { this.targetDepartmentId = targetDepartmentId; }
    public String getTargetCostCenter() { return targetCostCenter; }
    public void setTargetCostCenter(String targetCostCenter) { this.targetCostCenter = targetCostCenter; }
    public String getTargetProjectCode() { return targetProjectCode; }
    public void setTargetProjectCode(String targetProjectCode) { this.targetProjectCode = targetProjectCode; }
    public BigDecimal getAllocationRatio() { return allocationRatio; }
    public void setAllocationRatio(BigDecimal allocationRatio) { this.allocationRatio = allocationRatio; }
    public BigDecimal getAllocationBasisValue() { return allocationBasisValue; }
    public void setAllocationBasisValue(BigDecimal allocationBasisValue) { this.allocationBasisValue = allocationBasisValue; }
    public BigDecimal getAllocatedAmount() { return allocatedAmount; }
    public void setAllocatedAmount(BigDecimal allocatedAmount) { this.allocatedAmount = allocatedAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getLineRemark() { return lineRemark; }
    public void setLineRemark(String lineRemark) { this.lineRemark = lineRemark; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
