package com.bory.gad.report.catalog.dto;

/** 报表定义分页查询条件。 */
public class ReportDefinitionQuery {


    /** GROUP/COMPANY */
    private String scopeType;

    private Long categoryId;

    private String reportType;

    private String reportDomain;

    private String reportStatus;

    private String permissionCode;

    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public String getScopeType() { return scopeType; }
    public void setScopeType(String scopeType) { this.scopeType = scopeType; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public String getReportType() { return reportType; }
    public void setReportType(String reportType) { this.reportType = reportType; }
    public String getReportDomain() { return reportDomain; }
    public void setReportDomain(String reportDomain) { this.reportDomain = reportDomain; }
    public String getReportStatus() { return reportStatus; }
    public void setReportStatus(String reportStatus) { this.reportStatus = reportStatus; }
    public String getPermissionCode() { return permissionCode; }
    public void setPermissionCode(String permissionCode) { this.permissionCode = permissionCode; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
