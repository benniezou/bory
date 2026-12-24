package com.bory.gad.report.snapshot.dto;

/** 集团报表汇总批次完成/失败请求。 */
public class ReportGroupSummaryBatchActionRequest {

    private Integer companyCount;
    private String reason;

    public Integer getCompanyCount() {
        return companyCount;
    }

    public void setCompanyCount(Integer companyCount) {
        this.companyCount = companyCount;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
