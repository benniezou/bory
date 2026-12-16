package com.bory.gad.visitor.dto;

/** 敏感明文查看入参（证件号明文 / 手机号明文共用）。 */
public class VisitorIdentityRevealRequest {

    private Long companyId;

    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
