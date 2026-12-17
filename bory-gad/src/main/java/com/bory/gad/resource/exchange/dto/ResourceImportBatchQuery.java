package com.bory.gad.resource.exchange.dto;

/** 办公资源导入批次列表查询条件。 */
public class ResourceImportBatchQuery {

    private Long companyId;

    /** INDIVIDUAL/BATCH/SHARED */
    private String importType;

    /** 导入批次状态 */
    private String status;

    /** 匹配批次号/文件名 */
    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getImportType() { return importType; }
    public void setImportType(String importType) { this.importType = importType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
