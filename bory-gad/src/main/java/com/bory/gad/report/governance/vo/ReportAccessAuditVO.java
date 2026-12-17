package com.bory.gad.report.governance.vo;

/** 报表访问审计视图。 */
public class ReportAccessAuditVO {

    private String id;
    private String companyId;
    private String userId;
    private String reportId;
    private String reportRunId;
    private String accessType;
    private String accessResult;
    private String dataScopeSnapshot;
    private String parameterSummary;
    private String clientIp;
    private String userAgent;
    private String failureReason;
    private String accessedAt;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getCompanyId() {
        return companyId;
    }

    public void setCompanyId(String companyId) {
        this.companyId = companyId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getReportId() {
        return reportId;
    }

    public void setReportId(String reportId) {
        this.reportId = reportId;
    }

    public String getReportRunId() {
        return reportRunId;
    }

    public void setReportRunId(String reportRunId) {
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

    public String getAccessedAt() {
        return accessedAt;
    }

    public void setAccessedAt(String accessedAt) {
        this.accessedAt = accessedAt;
    }
}
