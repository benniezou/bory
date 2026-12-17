package com.bory.gad.report.catalog.dto;

/** 报表数据集新增/修改请求。queryTemplate 仅允许受控查询模板标识，禁止原始 SQL。 */
public class ReportDatasetUpsertRequest {

    private Long id;

    /** GROUP/COMPANY；不传时按 companyId 是否为空推断。 */
    private String scopeType;

    private Long companyId;

    private String datasetCode;

    private String datasetName;

    private String sourceDomain;

    /** VIEW/AGGREGATE/SNAPSHOT/API */
    private String datasetType;

    private String queryTemplate;

    private String fieldConfig;

    private String filterConfig;

    private String permissionConfig;

    /** REALTIME/SCHEDULED/MANUAL */
    private String refreshMode;

    private String reason;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getScopeType() { return scopeType; }
    public void setScopeType(String scopeType) { this.scopeType = scopeType; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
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
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
