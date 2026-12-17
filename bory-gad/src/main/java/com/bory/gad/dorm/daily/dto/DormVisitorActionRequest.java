package com.bory.gad.dorm.daily.dto;

/** 宿舍访客登记通用动作请求（确认/拒绝/取消共用）。 */
public class DormVisitorActionRequest {

    private Long companyId;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
