package com.bory.gad.report.run.dto;

/** 报表导出任务创建请求（export_no 由系统发号，必须携带字段脱敏与数据权限快照）。 */
public class ReportExportTaskCreateRequest {

    private Long companyId;
    /** 仅用于拒绝手工编号：非空即报错。 */
    private String exportNo;
    private Long reportId;
    private Long reportRunId;
    private String exportFormat;
    private String exportParameters;
    private String fieldSnapshot;
    private String permissionSnapshot;
    private Integer maskingApplied;
    private Long requestedBy;
    private String reason;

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
    public Long getRequestedBy() { return requestedBy; }
    public void setRequestedBy(Long requestedBy) { this.requestedBy = requestedBy; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
