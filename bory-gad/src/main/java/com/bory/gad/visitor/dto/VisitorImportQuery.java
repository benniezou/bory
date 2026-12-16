package com.bory.gad.visitor.dto;

/** 访客导入批次列表查询条件（companyId 必传，服务端只做范围收窄不放宽）。 */
public class VisitorImportQuery {

    private Long companyId;

    /** 批次状态 */
    private String status;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
