package com.bory.gad.report.catalog.dto;

/** 报表分类分页查询条件。 */
public class ReportCategoryQuery {


    /** GROUP/COMPANY */
    private String scopeType;

    private String status;

    private Long parentId;

    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public String getScopeType() { return scopeType; }
    public void setScopeType(String scopeType) { this.scopeType = scopeType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
