package com.bory.gad.report.governance.dto;

/** 报表访问授权撤销请求。 */
public class ReportPermissionRevokeRequest {

    private String reason;



    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
