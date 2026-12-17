package com.bory.gad.report.run.dto;

import java.time.LocalDateTime;

/** 报表导出任务动作请求：开始/完成/失败/取消/过期。 */
public class ReportExportTaskActionRequest {

    private Long companyId;
    private Long fileRelationId;
    private String fileName;
    private Long fileSize;
    private LocalDateTime expiresAt;
    private String errorMessage;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getFileRelationId() { return fileRelationId; }
    public void setFileRelationId(Long fileRelationId) { this.fileRelationId = fileRelationId; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public Long getFileSize() { return fileSize; }
    public void setFileSize(Long fileSize) { this.fileSize = fileSize; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public void setExpiresAt(LocalDateTime expiresAt) { this.expiresAt = expiresAt; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
