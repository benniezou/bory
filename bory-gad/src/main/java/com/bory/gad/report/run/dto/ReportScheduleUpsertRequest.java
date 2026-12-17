package com.bory.gad.report.run.dto;

import java.time.LocalDateTime;

/** 报表定时运行计划新增/修改请求。 */
public class ReportScheduleUpsertRequest {

    private Long companyId;
    private String scheduleCode;
    private String scheduleName;
    private Long reportId;
    private String scheduleType;
    private String scheduleExpression;
    private String timezoneCode;
    private String parameterConfig;
    private String exportFormat;
    private LocalDateTime nextRunAt;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getScheduleCode() { return scheduleCode; }
    public void setScheduleCode(String scheduleCode) { this.scheduleCode = scheduleCode; }
    public String getScheduleName() { return scheduleName; }
    public void setScheduleName(String scheduleName) { this.scheduleName = scheduleName; }
    public Long getReportId() { return reportId; }
    public void setReportId(Long reportId) { this.reportId = reportId; }
    public String getScheduleType() { return scheduleType; }
    public void setScheduleType(String scheduleType) { this.scheduleType = scheduleType; }
    public String getScheduleExpression() { return scheduleExpression; }
    public void setScheduleExpression(String scheduleExpression) { this.scheduleExpression = scheduleExpression; }
    public String getTimezoneCode() { return timezoneCode; }
    public void setTimezoneCode(String timezoneCode) { this.timezoneCode = timezoneCode; }
    public String getParameterConfig() { return parameterConfig; }
    public void setParameterConfig(String parameterConfig) { this.parameterConfig = parameterConfig; }
    public String getExportFormat() { return exportFormat; }
    public void setExportFormat(String exportFormat) { this.exportFormat = exportFormat; }
    public LocalDateTime getNextRunAt() { return nextRunAt; }
    public void setNextRunAt(LocalDateTime nextRunAt) { this.nextRunAt = nextRunAt; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
