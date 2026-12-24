package com.bory.gad.report.run.dto;

/** 报表定时运行计划状态变更请求。 */
public class ReportScheduleStatusRequest {

    private String status;
    private String reason;

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
