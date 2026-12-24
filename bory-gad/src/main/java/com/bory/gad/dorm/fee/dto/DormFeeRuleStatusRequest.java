package com.bory.gad.dorm.fee.dto;

/** 宿舍收费标准状态变更请求（DRAFT→ACTIVE、ACTIVE→INACTIVE、INACTIVE→ACTIVE）。 */
public class DormFeeRuleStatusRequest {

    private String status;
    private String reason;

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
