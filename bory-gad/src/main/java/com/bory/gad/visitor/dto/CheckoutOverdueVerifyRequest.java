package com.bory.gad.visitor.dto;

/** 超时待核实离访核实请求（05.10 核实离访）。 */
public class CheckoutOverdueVerifyRequest {

    private Long companyId;

    private Long checkinId;

    /** 核实后的实际离开时间（必填） */
    private String verifiedLeaveAt;

    private Long checkoutGateLocationId;

    /** 核实说明（必填，≤500 字） */
    private String remark;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getCheckinId() { return checkinId; }
    public void setCheckinId(Long checkinId) { this.checkinId = checkinId; }
    public String getVerifiedLeaveAt() { return verifiedLeaveAt; }
    public void setVerifiedLeaveAt(String verifiedLeaveAt) { this.verifiedLeaveAt = verifiedLeaveAt; }
    public Long getCheckoutGateLocationId() { return checkoutGateLocationId; }
    public void setCheckoutGateLocationId(Long checkoutGateLocationId) { this.checkoutGateLocationId = checkoutGateLocationId; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
