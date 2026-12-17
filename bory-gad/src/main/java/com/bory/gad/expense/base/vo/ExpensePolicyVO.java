package com.bory.gad.expense.base.vo;

/** 行政费用政策视图。 */
public class ExpensePolicyVO {

    private String id;
    private String companyId;
    private String policyCode;
    private String policyName;
    private String categoryId;
    private String sourceDomain;
    private String maxAmount;
    private String currencyCode;
    private Integer requiresInvoice;
    private Integer requiresReview;
    private Integer allowOverBudget;
    private String effectiveFrom;
    private String effectiveTo;
    private Integer policyVersion;
    private String policyStatus;
    private String policyDescription;
    private String createdBy;
    private String createdAt;
    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getPolicyCode() { return policyCode; }
    public void setPolicyCode(String policyCode) { this.policyCode = policyCode; }
    public String getPolicyName() { return policyName; }
    public void setPolicyName(String policyName) { this.policyName = policyName; }
    public String getCategoryId() { return categoryId; }
    public void setCategoryId(String categoryId) { this.categoryId = categoryId; }
    public String getSourceDomain() { return sourceDomain; }
    public void setSourceDomain(String sourceDomain) { this.sourceDomain = sourceDomain; }
    public String getMaxAmount() { return maxAmount; }
    public void setMaxAmount(String maxAmount) { this.maxAmount = maxAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public Integer getRequiresInvoice() { return requiresInvoice; }
    public void setRequiresInvoice(Integer requiresInvoice) { this.requiresInvoice = requiresInvoice; }
    public Integer getRequiresReview() { return requiresReview; }
    public void setRequiresReview(Integer requiresReview) { this.requiresReview = requiresReview; }
    public Integer getAllowOverBudget() { return allowOverBudget; }
    public void setAllowOverBudget(Integer allowOverBudget) { this.allowOverBudget = allowOverBudget; }
    public String getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(String effectiveFrom) { this.effectiveFrom = effectiveFrom; }
    public String getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(String effectiveTo) { this.effectiveTo = effectiveTo; }
    public Integer getPolicyVersion() { return policyVersion; }
    public void setPolicyVersion(Integer policyVersion) { this.policyVersion = policyVersion; }
    public String getPolicyStatus() { return policyStatus; }
    public void setPolicyStatus(String policyStatus) { this.policyStatus = policyStatus; }
    public String getPolicyDescription() { return policyDescription; }
    public void setPolicyDescription(String policyDescription) { this.policyDescription = policyDescription; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
