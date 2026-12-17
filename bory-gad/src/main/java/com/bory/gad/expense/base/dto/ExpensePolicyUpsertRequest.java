package com.bory.gad.expense.base.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 行政费用政策新增/修改请求。 */
public class ExpensePolicyUpsertRequest {

    private Long companyId;
    private String policyCode;
    private String policyName;
    private Long categoryId;
    private String sourceDomain;
    private BigDecimal maxAmount;
    private String currencyCode;
    private Integer requiresInvoice;
    private Integer requiresReview;
    private Integer allowOverBudget;
    private LocalDate effectiveFrom;
    private LocalDate effectiveTo;
    private Integer policyVersion;
    private String status;
    private String policyDescription;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getPolicyCode() { return policyCode; }
    public void setPolicyCode(String policyCode) { this.policyCode = policyCode; }
    public String getPolicyName() { return policyName; }
    public void setPolicyName(String policyName) { this.policyName = policyName; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public String getSourceDomain() { return sourceDomain; }
    public void setSourceDomain(String sourceDomain) { this.sourceDomain = sourceDomain; }
    public BigDecimal getMaxAmount() { return maxAmount; }
    public void setMaxAmount(BigDecimal maxAmount) { this.maxAmount = maxAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public Integer getRequiresInvoice() { return requiresInvoice; }
    public void setRequiresInvoice(Integer requiresInvoice) { this.requiresInvoice = requiresInvoice; }
    public Integer getRequiresReview() { return requiresReview; }
    public void setRequiresReview(Integer requiresReview) { this.requiresReview = requiresReview; }
    public Integer getAllowOverBudget() { return allowOverBudget; }
    public void setAllowOverBudget(Integer allowOverBudget) { this.allowOverBudget = allowOverBudget; }
    public LocalDate getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(LocalDate effectiveFrom) { this.effectiveFrom = effectiveFrom; }
    public LocalDate getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(LocalDate effectiveTo) { this.effectiveTo = effectiveTo; }
    public Integer getPolicyVersion() { return policyVersion; }
    public void setPolicyVersion(Integer policyVersion) { this.policyVersion = policyVersion; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getPolicyDescription() { return policyDescription; }
    public void setPolicyDescription(String policyDescription) { this.policyDescription = policyDescription; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
