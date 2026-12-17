package com.bory.gad.expense.budget.vo;

/** 预算调整单出参。 */
public class ExpenseBudgetAdjustmentVO {

    private String id;
    private String companyId;
    private String adjustmentNo;
    private String budgetId;
    private String adjustmentType;
    private String adjustmentAmount;
    private String currencyCode;
    private String sourceBudgetId;
    private String targetBudgetId;
    private String adjustmentReason;
    private String adjustmentStatus;
    private String reviewedBy;
    private String reviewedAt;
    private String createdBy;
    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getAdjustmentNo() { return adjustmentNo; }
    public void setAdjustmentNo(String adjustmentNo) { this.adjustmentNo = adjustmentNo; }
    public String getBudgetId() { return budgetId; }
    public void setBudgetId(String budgetId) { this.budgetId = budgetId; }
    public String getAdjustmentType() { return adjustmentType; }
    public void setAdjustmentType(String adjustmentType) { this.adjustmentType = adjustmentType; }
    public String getAdjustmentAmount() { return adjustmentAmount; }
    public void setAdjustmentAmount(String adjustmentAmount) { this.adjustmentAmount = adjustmentAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getSourceBudgetId() { return sourceBudgetId; }
    public void setSourceBudgetId(String sourceBudgetId) { this.sourceBudgetId = sourceBudgetId; }
    public String getTargetBudgetId() { return targetBudgetId; }
    public void setTargetBudgetId(String targetBudgetId) { this.targetBudgetId = targetBudgetId; }
    public String getAdjustmentReason() { return adjustmentReason; }
    public void setAdjustmentReason(String adjustmentReason) { this.adjustmentReason = adjustmentReason; }
    public String getAdjustmentStatus() { return adjustmentStatus; }
    public void setAdjustmentStatus(String adjustmentStatus) { this.adjustmentStatus = adjustmentStatus; }
    public String getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(String reviewedBy) { this.reviewedBy = reviewedBy; }
    public String getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(String reviewedAt) { this.reviewedAt = reviewedAt; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
