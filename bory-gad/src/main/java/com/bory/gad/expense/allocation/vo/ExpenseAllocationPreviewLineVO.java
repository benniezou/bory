package com.bory.gad.expense.allocation.vo;

/** 按规则试算单行出参。 */
public class ExpenseAllocationPreviewLineVO {

    private int lineNo;
    private String targetCompanyId;
    private String targetDepartmentId;
    private String targetCostCenter;
    private String targetProjectCode;
    private String ratio;
    private String basisValue;
    private String allocatedAmount;

    public int getLineNo() { return lineNo; }
    public void setLineNo(int lineNo) { this.lineNo = lineNo; }
    public String getTargetCompanyId() { return targetCompanyId; }
    public void setTargetCompanyId(String targetCompanyId) { this.targetCompanyId = targetCompanyId; }
    public String getTargetDepartmentId() { return targetDepartmentId; }
    public void setTargetDepartmentId(String targetDepartmentId) { this.targetDepartmentId = targetDepartmentId; }
    public String getTargetCostCenter() { return targetCostCenter; }
    public void setTargetCostCenter(String targetCostCenter) { this.targetCostCenter = targetCostCenter; }
    public String getTargetProjectCode() { return targetProjectCode; }
    public void setTargetProjectCode(String targetProjectCode) { this.targetProjectCode = targetProjectCode; }
    public String getRatio() { return ratio; }
    public void setRatio(String ratio) { this.ratio = ratio; }
    public String getBasisValue() { return basisValue; }
    public void setBasisValue(String basisValue) { this.basisValue = basisValue; }
    public String getAllocatedAmount() { return allocatedAmount; }
    public void setAllocatedAmount(String allocatedAmount) { this.allocatedAmount = allocatedAmount; }
}
