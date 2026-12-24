package com.bory.gad.affair.seal.dto;

/** 印章状态变更请求（V2.1）。 */
public class SealStatusRequest {

    /** ACTIVE/DISABLED/LOST/REVOKED */
    private String targetStatus;

    private String reason;

    public String getTargetStatus() { return targetStatus; }
    public void setTargetStatus(String targetStatus) { this.targetStatus = targetStatus; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
