package com.bory.gad.resource.category.dto;

/** 分类业务规则列表查询条件。 */
public class ResourceCategoryRuleQuery {

    private Long categoryId;

    /** LIFECYCLE/ALLOCATION/BOOKING/LOAN/MAINTENANCE/INSPECTION/WARNING */
    private String ruleType;

    /** GROUP/COMPANY/CATEGORY */
    private String scopeType;

    /** DRAFT/ACTIVE/DISABLED */
    private String status;

    private Long companyId;

    /** 匹配规则编码/规则名称 */
    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public String getRuleType() { return ruleType; }
    public void setRuleType(String ruleType) { this.ruleType = ruleType; }
    public String getScopeType() { return scopeType; }
    public void setScopeType(String scopeType) { this.scopeType = scopeType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
