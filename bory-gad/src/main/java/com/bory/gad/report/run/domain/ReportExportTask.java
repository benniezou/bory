package com.bory.gad.report.run.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/** GAD报表导出任务（gad_report_export_task）。 */
@TableName("gad_report_export_task")
public class ReportExportTask {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("export_no")
    private String exportNo;

    @TableField("report_id")
    private Long reportId;

    @TableField("report_run_id")
    private Long reportRunId;

    @TableField("export_format")
    private String exportFormat;

    @TableField("export_parameters")
    private String exportParameters;

    @TableField("field_snapshot")
    private String fieldSnapshot;

    @TableField("permission_snapshot")
    private String permissionSnapshot;

    @TableField("masking_applied")
    private Integer maskingApplied;

    @TableField("task_status")
    private String taskStatus;

    @TableField("file_relation_id")
    private Long fileRelationId;

    @TableField("file_name")
    private String fileName;

    @TableField("file_size")
    private Long fileSize;

    @TableField("expires_at")
    private LocalDateTime expiresAt;

    @TableField("error_message")
    private String errorMessage;

    @TableField("requested_by")
    private Long requestedBy;

    @TableField("requested_at")
    private LocalDateTime requestedAt;

    @TableField("completed_at")
    private LocalDateTime completedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getExportNo() { return exportNo; }
    public void setExportNo(String exportNo) { this.exportNo = exportNo; }
    public Long getReportId() { return reportId; }
    public void setReportId(Long reportId) { this.reportId = reportId; }
    public Long getReportRunId() { return reportRunId; }
    public void setReportRunId(Long reportRunId) { this.reportRunId = reportRunId; }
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
    public Long getRequestedBy() { return requestedBy; }
    public void setRequestedBy(Long requestedBy) { this.requestedBy = requestedBy; }
    public LocalDateTime getRequestedAt() { return requestedAt; }
    public void setRequestedAt(LocalDateTime requestedAt) { this.requestedAt = requestedAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
}
