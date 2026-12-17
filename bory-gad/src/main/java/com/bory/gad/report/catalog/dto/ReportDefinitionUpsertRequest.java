package com.bory.gad.report.catalog.dto;

/** 报表定义新增/修改请求。 */
public class ReportDefinitionUpsertRequest {

    private Long id;

    /** GROUP/COMPANY；不传时按 companyId 是否为空推断。 */
    private String scopeType;

    private Long companyId;

    private String reportCode;

    private String reportName;

    private Long categoryId;

    /** TABLE/CHART/DASHBOARD/DETAIL/MIXED */
    private String reportType;

    /** GAD-01 ~ GAD-11 */
    private String reportDomain;

    private String reportDescription;

    private Long datasetId;

    private String reportConfig;

    private String defaultParameters;

    private String defaultSortConfig;

    private String permissionCode;

    private String reason;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getScopeType() { return scopeType; }
    public void setScopeType(String scopeType) { this.scopeType = scopeType; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getReportCode() { return reportCode; }
    public void setReportCode(String reportCode) { this.reportCode = reportCode; }
    public String getReportName() { return reportName; }
    public void setReportName(String reportName) { this.reportName = reportName; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public String getReportType() { return reportType; }
    public void setReportType(String reportType) { this.reportType = reportType; }
    public String getReportDomain() { return reportDomain; }
    public void setReportDomain(String reportDomain) { this.reportDomain = reportDomain; }
    public String getReportDescription() { return reportDescription; }
    public void setReportDescription(String reportDescription) { this.reportDescription = reportDescription; }
    public Long getDatasetId() { return datasetId; }
    public void setDatasetId(Long datasetId) { this.datasetId = datasetId; }
    public String getReportConfig() { return reportConfig; }
    public void setReportConfig(String reportConfig) { this.reportConfig = reportConfig; }
    public String getDefaultParameters() { return defaultParameters; }
    public void setDefaultParameters(String defaultParameters) { this.defaultParameters = defaultParameters; }
    public String getDefaultSortConfig() { return defaultSortConfig; }
    public void setDefaultSortConfig(String defaultSortConfig) { this.defaultSortConfig = defaultSortConfig; }
    public String getPermissionCode() { return permissionCode; }
    public void setPermissionCode(String permissionCode) { this.permissionCode = permissionCode; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
