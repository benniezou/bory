package com.bory.gad.resource.category.dto;

import java.time.LocalDateTime;

/** 分类业务规则新增/修改请求。 */
public class ResourceCategoryRuleUpsertRequest {

    private Long id;

    private Long categoryId;

    private String ruleType;

    private String ruleCode;

    private String ruleName;

    /** GROUP/COMPANY/CATEGORY */
    private String scopeType;

    private Long companyId;

    /** GROUP_MANDATORY/GROUP_DEFAULT/COMPANY_OVERRIDE/CATEGORY_EXTRA/CATEGORY */
    private String priorityLevel;

    /** 规则配置 JSON */
    private String ruleConfig;

    private LocalDateTime effectiveFrom;

    private LocalDateTime effectiveTo;

    private String changeReason;

    /** 影响范围分析快照（JSON，可选） */
    private String impactSnapshot;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public String getRuleType() { return ruleType; }
    public void setRuleType(String ruleType) { this.ruleType = ruleType; }
    public String getRuleCode() { return ruleCode; }
    public void setRuleCode(String ruleCode) { this.ruleCode = ruleCode; }
    public String getRuleName() { return ruleName; }
    public void setRuleName(String ruleName) { this.ruleName = ruleName; }
    public String getScopeType() { return scopeType; }
    public void setScopeType(String scopeType) { this.scopeType = scopeType; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getPriorityLevel() { return priorityLevel; }
    public void setPriorityLevel(String priorityLevel) { this.priorityLevel = priorityLevel; }
    public String getRuleConfig() { return ruleConfig; }
    public void setRuleConfig(String ruleConfig) { this.ruleConfig = ruleConfig; }
    public LocalDateTime getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(LocalDateTime effectiveFrom) { this.effectiveFrom = effectiveFrom; }
    public LocalDateTime getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(LocalDateTime effectiveTo) { this.effectiveTo = effectiveTo; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public String getImpactSnapshot() { return impactSnapshot; }
    public void setImpactSnapshot(String impactSnapshot) { this.impactSnapshot = impactSnapshot; }
}
