package com.bory.gad.expense.allocation.dto;

import java.math.BigDecimal;

/** 分摊试算目标行入参。 */
public class ExpenseAllocationPreviewItem {

    private Long targetCompanyId;
    private Long targetDepartmentId;
    private String targetCostCenter;
    private String targetProjectCode;
    private BigDecimal basisValue;
    private BigDecimal ratio;

    public Long getTargetCompanyId() { return targetCompanyId; }
    public void setTargetCompanyId(Long targetCompanyId) { this.targetCompanyId = targetCompanyId; }
    public Long getTargetDepartmentId() { return targetDepartmentId; }
    public void setTargetDepartmentId(Long targetDepartmentId) { this.targetDepartmentId = targetDepartmentId; }
    public String getTargetCostCenter() { return targetCostCenter; }
    public void setTargetCostCenter(String targetCostCenter) { this.targetCostCenter = targetCostCenter; }
    public String getTargetProjectCode() { return targetProjectCode; }
    public void setTargetProjectCode(String targetProjectCode) { this.targetProjectCode = targetProjectCode; }
    public BigDecimal getBasisValue() { return basisValue; }
    public void setBasisValue(BigDecimal basisValue) { this.basisValue = basisValue; }
    public BigDecimal getRatio() { return ratio; }
    public void setRatio(BigDecimal ratio) { this.ratio = ratio; }
}
