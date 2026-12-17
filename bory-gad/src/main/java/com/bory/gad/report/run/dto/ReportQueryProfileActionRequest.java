package com.bory.gad.report.run.dto;

/** 用户报表查询方案动作请求：设默认（忽略 status）/状态变更（status=ACTIVE/INACTIVE）。 */
public class ReportQueryProfileActionRequest {

    private Long companyId;
    private String status;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
