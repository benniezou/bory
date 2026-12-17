package com.bory.gad.dorm.fee.dto;

/** 宿舍费用账单动作请求（确认 / 发布 / 作废，带可选变更原因）。 */
public class DormBillActionRequest {

    private Long companyId;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
