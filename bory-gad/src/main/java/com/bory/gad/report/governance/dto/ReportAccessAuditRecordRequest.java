package com.bory.gad.report.governance.dto;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/** 报表访问审计登记请求（只追加，不提供修改/删除）。 */
public class ReportAccessAuditRecordRequest {

    private Long companyId;
    private Long userId;
    private Long reportId;
    private Long reportRunId;
    private String accessType;
    private String accessResult;
    private String dataScopeSnapshot;
    private String parameterSummary;
    private String clientIp;
    private String userAgent;
    private String failureReason;
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime accessedAt;
    private String reason;

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getReportId() {
        return reportId;
    }

    public void setReportId(Long reportId) {
        this.reportId = reportId;
    }

    public Long getReportRunId() {
        return reportRunId;
    }

    public void setReportRunId(Long reportRunId) {
        this.reportRunId = reportRunId;
    }

    public String getAccessType() {
        return accessType;
    }

    public void setAccessType(String accessType) {
        this.accessType = accessType;
    }

    public String getAccessResult() {
        return accessResult;
    }

    public void setAccessResult(String accessResult) {
        this.accessResult = accessResult;
    }

    public String getDataScopeSnapshot() {
        return dataScopeSnapshot;
    }

    public void setDataScopeSnapshot(String dataScopeSnapshot) {
        this.dataScopeSnapshot = dataScopeSnapshot;
    }

    public String getParameterSummary() {
        return parameterSummary;
    }

    public void setParameterSummary(String parameterSummary) {
        this.parameterSummary = parameterSummary;
    }

    public String getClientIp() {
        return clientIp;
    }

    public void setClientIp(String clientIp) {
        this.clientIp = clientIp;
    }

    public String getUserAgent() {
        return userAgent;
    }

    public void setUserAgent(String userAgent) {
        this.userAgent = userAgent;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public void setFailureReason(String failureReason) {
        this.failureReason = failureReason;
    }

    public LocalDateTime getAccessedAt() {
        return accessedAt;
    }

    public void setAccessedAt(LocalDateTime accessedAt) {
        this.accessedAt = accessedAt;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
