package com.bory.gad.dorm.maintenance.dto;

/** 宿舍维修单验收请求（COMPLETED → VERIFIED / IN_PROGRESS 返工）。 */
public class DormMaintenanceVerifyRequest {

    private String verificationResult;
    private String reason;

    public String getVerificationResult() { return verificationResult; }
    public void setVerificationResult(String verificationResult) { this.verificationResult = verificationResult; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
