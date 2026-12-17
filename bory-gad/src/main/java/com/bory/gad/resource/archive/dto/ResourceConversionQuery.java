package com.bory.gad.resource.archive.dto;

/** 资源形态转换单列表查询条件。 */
public class ResourceConversionQuery {

    private Long companyId;

    private Long sourceResourceId;

    /** DRAFT/SUBMITTED/APPROVED/REJECTED/COMPLETED/CANCELLED */
    private String status;

    /** 匹配转换单号 */
    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSourceResourceId() { return sourceResourceId; }
    public void setSourceResourceId(Long sourceResourceId) { this.sourceResourceId = sourceResourceId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
