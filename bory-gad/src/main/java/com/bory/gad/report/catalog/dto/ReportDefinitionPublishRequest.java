package com.bory.gad.report.catalog.dto;

/** 报表定义发布请求。 */
public class ReportDefinitionPublishRequest {


    private String reason;

    private String changeReason;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
