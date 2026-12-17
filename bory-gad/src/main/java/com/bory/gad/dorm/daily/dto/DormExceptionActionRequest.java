package com.bory.gad.dorm.daily.dto;

/** 宿舍业务异常复核关闭请求（RESOLVED → CLOSED）。 */
public class DormExceptionActionRequest {

    private Long companyId;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
