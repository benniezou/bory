package com.bory.gad.expense.base.dto;

/** 行政费用政策升级版本请求。 */
public class ExpensePolicyVersionRequest {

    private Long companyId;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
