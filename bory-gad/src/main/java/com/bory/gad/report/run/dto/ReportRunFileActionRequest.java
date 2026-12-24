package com.bory.gad.report.run.dto;

/** 报表运行结果文件动作请求（失效/停用）。 */
public class ReportRunFileActionRequest {

    private String reason;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
