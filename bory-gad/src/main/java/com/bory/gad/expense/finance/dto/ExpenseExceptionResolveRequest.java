package com.bory.gad.expense.finance.dto;

/** 行政费用异常记录解决请求（exceptionStatus 取 RESOLVED 或 IGNORED，必须填写处理结果）。 */
public class ExpenseExceptionResolveRequest {

    private Long companyId;
    private String exceptionStatus;
    private String resolution;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getExceptionStatus() { return exceptionStatus; }
    public void setExceptionStatus(String exceptionStatus) { this.exceptionStatus = exceptionStatus; }
    public String getResolution() { return resolution; }
    public void setResolution(String resolution) { this.resolution = resolution; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
