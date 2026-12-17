package com.bory.gad.report.run.dto;

/** 用户报表查询方案新增/修改请求。 */
public class ReportQueryProfileUpsertRequest {

    private Long companyId;
    private Long userId;
    private Long reportId;
    private String profileCode;
    private String profileName;
    private Integer isDefault;
    private String filterConfig;
    private String columnConfig;
    private String sortConfig;
    private String groupConfig;
    private String chartConfig;
    private String visibility;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getReportId() { return reportId; }
    public void setReportId(Long reportId) { this.reportId = reportId; }
    public String getProfileCode() { return profileCode; }
    public void setProfileCode(String profileCode) { this.profileCode = profileCode; }
    public String getProfileName() { return profileName; }
    public void setProfileName(String profileName) { this.profileName = profileName; }
    public Integer getIsDefault() { return isDefault; }
    public void setIsDefault(Integer isDefault) { this.isDefault = isDefault; }
    public String getFilterConfig() { return filterConfig; }
    public void setFilterConfig(String filterConfig) { this.filterConfig = filterConfig; }
    public String getColumnConfig() { return columnConfig; }
    public void setColumnConfig(String columnConfig) { this.columnConfig = columnConfig; }
    public String getSortConfig() { return sortConfig; }
    public void setSortConfig(String sortConfig) { this.sortConfig = sortConfig; }
    public String getGroupConfig() { return groupConfig; }
    public void setGroupConfig(String groupConfig) { this.groupConfig = groupConfig; }
    public String getChartConfig() { return chartConfig; }
    public void setChartConfig(String chartConfig) { this.chartConfig = chartConfig; }
    public String getVisibility() { return visibility; }
    public void setVisibility(String visibility) { this.visibility = visibility; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
