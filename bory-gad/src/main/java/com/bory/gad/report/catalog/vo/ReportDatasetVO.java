package com.bory.gad.report.catalog.vo;

/** 报表数据集视图。 */
public class ReportDatasetVO {

    private String id;
    private String companyId;
    private String scopeType;
    private String datasetCode;
    private String datasetName;
    private String sourceDomain;
    private String datasetType;
    private String queryTemplate;
    private String fieldConfig;
    private String filterConfig;
    private String permissionConfig;
    private String refreshMode;
    private Integer datasetVersion;
    private String datasetStatus;
    private String createdBy;
    private String createdAt;
    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getScopeType() { return scopeType; }
    public void setScopeType(String scopeType) { this.scopeType = scopeType; }
    public String getDatasetCode() { return datasetCode; }
    public void setDatasetCode(String datasetCode) { this.datasetCode = datasetCode; }
    public String getDatasetName() { return datasetName; }
    public void setDatasetName(String datasetName) { this.datasetName = datasetName; }
    public String getSourceDomain() { return sourceDomain; }
    public void setSourceDomain(String sourceDomain) { this.sourceDomain = sourceDomain; }
    public String getDatasetType() { return datasetType; }
    public void setDatasetType(String datasetType) { this.datasetType = datasetType; }
    public String getQueryTemplate() { return queryTemplate; }
    public void setQueryTemplate(String queryTemplate) { this.queryTemplate = queryTemplate; }
    public String getFieldConfig() { return fieldConfig; }
    public void setFieldConfig(String fieldConfig) { this.fieldConfig = fieldConfig; }
    public String getFilterConfig() { return filterConfig; }
    public void setFilterConfig(String filterConfig) { this.filterConfig = filterConfig; }
    public String getPermissionConfig() { return permissionConfig; }
    public void setPermissionConfig(String permissionConfig) { this.permissionConfig = permissionConfig; }
    public String getRefreshMode() { return refreshMode; }
    public void setRefreshMode(String refreshMode) { this.refreshMode = refreshMode; }
    public Integer getDatasetVersion() { return datasetVersion; }
    public void setDatasetVersion(Integer datasetVersion) { this.datasetVersion = datasetVersion; }
    public String getDatasetStatus() { return datasetStatus; }
    public void setDatasetStatus(String datasetStatus) { this.datasetStatus = datasetStatus; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
