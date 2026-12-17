package com.bory.gad.report.run.vo;

/** 报表导出任务视图（含创建时固化的字段/权限/脱敏快照）。 */
public class ReportExportTaskVO {

    private String id;
    private String companyId;
    private String exportNo;
    private String reportId;
    private String reportRunId;
    private String exportFormat;
    private String exportParameters;
    private String fieldSnapshot;
    private String permissionSnapshot;
    private Integer maskingApplied;
    private String taskStatus;
    private String fileRelationId;
    private String fileName;
    private Long fileSize;
    private String expiresAt;
    private String errorMessage;
    private String requestedBy;
    private String requestedAt;
    private String completedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getExportNo() { return exportNo; }
    public void setExportNo(String exportNo) { this.exportNo = exportNo; }
    public String getReportId() { return reportId; }
    public void setReportId(String reportId) { this.reportId = reportId; }
    public String getReportRunId() { return reportRunId; }
    public void setReportRunId(String reportRunId) { this.reportRunId = reportRunId; }
    public String getExportFormat() { return exportFormat; }
    public void setExportFormat(String exportFormat) { this.exportFormat = exportFormat; }
    public String getExportParameters() { return exportParameters; }
    public void setExportParameters(String exportParameters) { this.exportParameters = exportParameters; }
    public String getFieldSnapshot() { return fieldSnapshot; }
    public void setFieldSnapshot(String fieldSnapshot) { this.fieldSnapshot = fieldSnapshot; }
    public String getPermissionSnapshot() { return permissionSnapshot; }
    public void setPermissionSnapshot(String permissionSnapshot) { this.permissionSnapshot = permissionSnapshot; }
    public Integer getMaskingApplied() { return maskingApplied; }
    public void setMaskingApplied(Integer maskingApplied) { this.maskingApplied = maskingApplied; }
    public String getTaskStatus() { return taskStatus; }
    public void setTaskStatus(String taskStatus) { this.taskStatus = taskStatus; }
    public String getFileRelationId() { return fileRelationId; }
    public void setFileRelationId(String fileRelationId) { this.fileRelationId = fileRelationId; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public Long getFileSize() { return fileSize; }
    public void setFileSize(Long fileSize) { this.fileSize = fileSize; }
    public String getExpiresAt() { return expiresAt; }
    public void setExpiresAt(String expiresAt) { this.expiresAt = expiresAt; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public String getRequestedBy() { return requestedBy; }
    public void setRequestedBy(String requestedBy) { this.requestedBy = requestedBy; }
    public String getRequestedAt() { return requestedAt; }
    public void setRequestedAt(String requestedAt) { this.requestedAt = requestedAt; }
    public String getCompletedAt() { return completedAt; }
    public void setCompletedAt(String completedAt) { this.completedAt = completedAt; }
}
