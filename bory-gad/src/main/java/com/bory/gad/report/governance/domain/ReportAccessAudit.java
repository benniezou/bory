package com.bory.gad.report.governance.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** GAD-11 批次9C 报表访问审计（gad_report_access_audit，只追加）。 */
@TableName("gad_report_access_audit")
public class ReportAccessAudit implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("user_id")
    private Long userId;

    @TableField("report_id")
    private Long reportId;

    @TableField("report_run_id")
    private Long reportRunId;

    @TableField("access_type")
    private String accessType;

    @TableField("access_result")
    private String accessResult;

    @TableField("data_scope_snapshot")
    private String dataScopeSnapshot;

    @TableField("parameter_summary")
    private String parameterSummary;

    @TableField("client_ip")
    private String clientIp;

    @TableField("user_agent")
    private String userAgent;

    @TableField("failure_reason")
    private String failureReason;

    @TableField("accessed_at")
    private LocalDateTime accessedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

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
}
