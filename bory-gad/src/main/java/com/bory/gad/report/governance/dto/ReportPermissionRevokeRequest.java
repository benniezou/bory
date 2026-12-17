package com.bory.gad.report.governance.dto;

/** 报表访问授权撤销请求。 */
public class ReportPermissionRevokeRequest {

    private Long companyId;
    private String reason;

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
