package com.bory.gad.resource.exchange.dto;

/** 办公资源个人查询方案新增/编辑请求（gad_resource_query_profile）。 */
public class ResourceQueryProfileUpsertRequest {

    private Long companyId;

    private Long employeeId;

    private String profileCode;

    private String profileName;

    private String queryConfig;

    private String columnConfig;

    private String sortConfig;

    /** 0/1，默认 0 */
    private Integer isDefault;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
    public String getProfileCode() { return profileCode; }
    public void setProfileCode(String profileCode) { this.profileCode = profileCode; }
    public String getProfileName() { return profileName; }
    public void setProfileName(String profileName) { this.profileName = profileName; }
    public String getQueryConfig() { return queryConfig; }
    public void setQueryConfig(String queryConfig) { this.queryConfig = queryConfig; }
    public String getColumnConfig() { return columnConfig; }
    public void setColumnConfig(String columnConfig) { this.columnConfig = columnConfig; }
    public String getSortConfig() { return sortConfig; }
    public void setSortConfig(String sortConfig) { this.sortConfig = sortConfig; }
    public Integer getIsDefault() { return isDefault; }
    public void setIsDefault(Integer isDefault) { this.isDefault = isDefault; }
}
