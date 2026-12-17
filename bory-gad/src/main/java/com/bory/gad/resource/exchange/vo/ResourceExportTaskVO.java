package com.bory.gad.resource.exchange.vo;

/** 办公资源导出任务视图。 */
public class ResourceExportTaskVO {

    private String id;

    private String companyId;

    private String exportNo;

    private String exportType;

    private String querySnapshot;

    private String fieldConfig;

    private String permissionSnapshot;

    private String maskConfig;

    private String status;

    private String operatorId;

    private String requestedAt;

    private String completedAt;

    private String fileRelationId;

    private String expireAt;

    private Integer totalRows;

    private String errorMessage;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getExportNo() { return exportNo; }
    public void setExportNo(String exportNo) { this.exportNo = exportNo; }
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
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getOperatorId() { return operatorId; }
    public void setOperatorId(String operatorId) { this.operatorId = operatorId; }
    public String getRequestedAt() { return requestedAt; }
    public void setRequestedAt(String requestedAt) { this.requestedAt = requestedAt; }
    public String getCompletedAt() { return completedAt; }
    public void setCompletedAt(String completedAt) { this.completedAt = completedAt; }
    public String getFileRelationId() { return fileRelationId; }
    public void setFileRelationId(String fileRelationId) { this.fileRelationId = fileRelationId; }
    public String getExpireAt() { return expireAt; }
    public void setExpireAt(String expireAt) { this.expireAt = expireAt; }
    public Integer getTotalRows() { return totalRows; }
    public void setTotalRows(Integer totalRows) { this.totalRows = totalRows; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
