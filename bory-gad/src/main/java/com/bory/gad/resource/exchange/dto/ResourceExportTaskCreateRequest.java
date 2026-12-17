package com.bory.gad.resource.exchange.dto;

/** 办公资源导出任务新增请求（gad_resource_export_task）。 */
public class ResourceExportTaskCreateRequest {

    private Long companyId;

    /** RESOURCE/HISTORY/ATTACHMENT_LIST */
    private String exportType;

    private String querySnapshot;

    private String fieldConfig;

    private String permissionSnapshot;

    private String maskConfig;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getExportType() { return exportType; }
    public void setExportType(String exportType) { this.exportType = exportType; }
    public String getQuerySnapshot() { return querySnapshot; }
    public void setQuerySnapshot(String querySnapshot) { this.querySnapshot = querySnapshot; }
    public String getFieldConfig() { return fieldConfig; }
    public void setFieldConfig(String fieldConfig) { this.fieldConfig = fieldConfig; }
    public String getPermissionSnapshot() { return permissionSnapshot; }
    public void setPermissionSnapshot(String permissionSnapshot) { this.permissionSnapshot = permissionSnapshot; }
    public String getMaskConfig() { return maskConfig; }
    public void setMaskConfig(String maskConfig) { this.maskConfig = maskConfig; }
}
