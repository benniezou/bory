package com.bory.gad.expense.bill.vo;

/** 行政费用明细视图。 */
public class ExpenseBillLineVO {

    private String id;
    private String expenseId;
    private Integer lineNo;
    private String sourceLineId;
    private String lineDescription;
    private String expenseCategoryId;
    private String quantity;
    private String unitCode;
    private String unitPrice;
    private String netAmount;
    private String taxRate;
    private String taxAmount;
    private String grossAmount;
    private String departmentId;
    private String costCenterCode;
    private String projectCode;
    private String remark;
    private String createdAt;
    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getExpenseId() { return expenseId; }
    public void setExpenseId(String expenseId) { this.expenseId = expenseId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public String getSourceLineId() { return sourceLineId; }
    public void setSourceLineId(String sourceLineId) { this.sourceLineId = sourceLineId; }
    public String getLineDescription() { return lineDescription; }
    public void setLineDescription(String lineDescription) { this.lineDescription = lineDescription; }
    public String getExpenseCategoryId() { return expenseCategoryId; }
    public void setExpenseCategoryId(String expenseCategoryId) { this.expenseCategoryId = expenseCategoryId; }
    public String getQuantity() { return quantity; }
    public void setQuantity(String quantity) { this.quantity = quantity; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public String getUnitPrice() { return unitPrice; }
    public void setUnitPrice(String unitPrice) { this.unitPrice = unitPrice; }
    public String getNetAmount() { return netAmount; }
    public void setNetAmount(String netAmount) { this.netAmount = netAmount; }
    public String getTaxRate() { return taxRate; }
    public void setTaxRate(String taxRate) { this.taxRate = taxRate; }
    public String getTaxAmount() { return taxAmount; }
    public void setTaxAmount(String taxAmount) { this.taxAmount = taxAmount; }
    public String getGrossAmount() { return grossAmount; }
    public void setGrossAmount(String grossAmount) { this.grossAmount = grossAmount; }
    public String getDepartmentId() { return departmentId; }
    public void setDepartmentId(String departmentId) { this.departmentId = departmentId; }
    public String getCostCenterCode() { return costCenterCode; }
    public void setCostCenterCode(String costCenterCode) { this.costCenterCode = costCenterCode; }
    public String getProjectCode() { return projectCode; }
    public void setProjectCode(String projectCode) { this.projectCode = projectCode; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
