package com.bory.gad.report.catalog.dto;

/** 报表数据集分页查询条件。 */
public class ReportDatasetQuery {


    /** GROUP/COMPANY */
    private String scopeType;

    private String sourceDomain;

    private String datasetType;

    private String refreshMode;

    private String datasetStatus;

    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public String getScopeType() { return scopeType; }
    public void setScopeType(String scopeType) { this.scopeType = scopeType; }
    public String getSourceDomain() { return sourceDomain; }
    public void setSourceDomain(String sourceDomain) { this.sourceDomain = sourceDomain; }
    public String getDatasetType() { return datasetType; }
    public void setDatasetType(String datasetType) { this.datasetType = datasetType; }
    public String getRefreshMode() { return refreshMode; }
    public void setRefreshMode(String refreshMode) { this.refreshMode = refreshMode; }
    public String getDatasetStatus() { return datasetStatus; }
    public void setDatasetStatus(String datasetStatus) { this.datasetStatus = datasetStatus; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
