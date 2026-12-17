package com.bory.gad.report.run.dto;

/** 报表运行动作请求：开始/完成/失败/取消。 */
public class ReportRunActionRequest {

    private Long companyId;
    private Long resultCount;
    private Long executionDurationMs;
    private String errorMessage;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getResultCount() { return resultCount; }
    public void setResultCount(Long resultCount) { this.resultCount = resultCount; }
    public Long getExecutionDurationMs() { return executionDurationMs; }
    public void setExecutionDurationMs(Long executionDurationMs) { this.executionDurationMs = executionDurationMs; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
