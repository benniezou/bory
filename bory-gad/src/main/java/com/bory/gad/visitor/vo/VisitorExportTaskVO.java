package com.bory.gad.visitor.vo;

/** 访客导出任务出参（resultSnapshot 为脱敏结果快照，过期后置空）。 */
public class VisitorExportTaskVO {

    private String id;

    private String companyId;

    private String exportNo;

    private String exportType;

    private String querySnapshot;

    private String fieldSnapshot;

    private String maskingConfig;

    private String exportStatus;

    private String requestedBy;

    private String requestedAt;

    private String completedAt;

    private String fileRelationId;

    private String expiresAt;

    private String failureReason;

    private Integer resultRowCount;

    private String resultSnapshot;

    private String createdAt;

    private String updatedAt;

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
    public String getFieldSnapshot() { return fieldSnapshot; }
    public void setFieldSnapshot(String fieldSnapshot) { this.fieldSnapshot = fieldSnapshot; }
    public String getMaskingConfig() { return maskingConfig; }
    public void setMaskingConfig(String maskingConfig) { this.maskingConfig = maskingConfig; }
    public String getExportStatus() { return exportStatus; }
    public void setExportStatus(String exportStatus) { this.exportStatus = exportStatus; }
    public String getRequestedBy() { return requestedBy; }
    public void setRequestedBy(String requestedBy) { this.requestedBy = requestedBy; }
    public String getRequestedAt() { return requestedAt; }
    public void setRequestedAt(String requestedAt) { this.requestedAt = requestedAt; }
    public String getCompletedAt() { return completedAt; }
    public void setCompletedAt(String completedAt) { this.completedAt = completedAt; }
    public String getFileRelationId() { return fileRelationId; }
    public void setFileRelationId(String fileRelationId) { this.fileRelationId = fileRelationId; }
    public String getExpiresAt() { return expiresAt; }
    public void setExpiresAt(String expiresAt) { this.expiresAt = expiresAt; }
    public String getFailureReason() { return failureReason; }
    public void setFailureReason(String failureReason) { this.failureReason = failureReason; }
    public Integer getResultRowCount() { return resultRowCount; }
    public void setResultRowCount(Integer resultRowCount) { this.resultRowCount = resultRowCount; }
    public String getResultSnapshot() { return resultSnapshot; }
    public void setResultSnapshot(String resultSnapshot) { this.resultSnapshot = resultSnapshot; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
