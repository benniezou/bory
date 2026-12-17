package com.bory.gad.report.catalog.dto;

/** 报表定义发布请求。 */
public class ReportDefinitionPublishRequest {

    private Long companyId;

    private String reason;

    private String changeReason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
