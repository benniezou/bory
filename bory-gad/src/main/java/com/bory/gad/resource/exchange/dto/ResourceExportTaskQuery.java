package com.bory.gad.resource.exchange.dto;

/** 办公资源导出任务列表查询条件。 */
public class ResourceExportTaskQuery {

    private Long companyId;

    /** RESOURCE/HISTORY/ATTACHMENT_LIST */
    private String exportType;

    /** 导出任务状态 */
    private String status;

    /** 匹配导出任务编号 */
    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getExportType() { return exportType; }
    public void setExportType(String exportType) { this.exportType = exportType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
