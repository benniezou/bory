package com.bory.gad.resource.category.dto;

/** 属性模板列表查询条件。 */
public class ResourceAttributeTemplateQuery {

    private Long companyId;

    /** GROUP/COMPANY */
    private String scopeType;

    /** DRAFT/ACTIVE/DISABLED */
    private String status;

    /** 匹配模板编码/模板名称 */
    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getScopeType() { return scopeType; }
    public void setScopeType(String scopeType) { this.scopeType = scopeType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
