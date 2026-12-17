package com.bory.gad.expense.allocation.dto;

import java.time.LocalDate;

/** 费用分摊规则新增/修改请求。 */
public class ExpenseAllocationRuleUpsertRequest {

    private Long companyId;
    private String ruleCode;
    private String ruleName;
    private String ruleType;
    private String sourceDomain;
    private Long expenseCategoryId;
    private String allocationBasis;
    private String ruleConfig;
    private LocalDate effectiveFrom;
    private LocalDate effectiveTo;
    private Integer ruleVersion;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getRuleCode() { return ruleCode; }
    public void setRuleCode(String ruleCode) { this.ruleCode = ruleCode; }
    public String getRuleName() { return ruleName; }
    public void setRuleName(String ruleName) { this.ruleName = ruleName; }
    public String getRuleType() { return ruleType; }
    public void setRuleType(String ruleType) { this.ruleType = ruleType; }
    public String getSourceDomain() { return sourceDomain; }
    public void setSourceDomain(String sourceDomain) { this.sourceDomain = sourceDomain; }
    public Long getExpenseCategoryId() { return expenseCategoryId; }
    public void setExpenseCategoryId(Long expenseCategoryId) { this.expenseCategoryId = expenseCategoryId; }
    public String getAllocationBasis() { return allocationBasis; }
    public void setAllocationBasis(String allocationBasis) { this.allocationBasis = allocationBasis; }
    public String getRuleConfig() { return ruleConfig; }
    public void setRuleConfig(String ruleConfig) { this.ruleConfig = ruleConfig; }
    public LocalDate getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(LocalDate effectiveFrom) { this.effectiveFrom = effectiveFrom; }
    public LocalDate getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(LocalDate effectiveTo) { this.effectiveTo = effectiveTo; }
    public Integer getRuleVersion() { return ruleVersion; }
    public void setRuleVersion(Integer ruleVersion) { this.ruleVersion = ruleVersion; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
