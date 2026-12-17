package com.bory.gad.dorm.maintenance.dto;

/** 宿舍维修单验收请求（COMPLETED → VERIFIED / IN_PROGRESS 返工）。 */
public class DormMaintenanceVerifyRequest {

    private Long companyId;
    private String verificationResult;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getVerificationResult() { return verificationResult; }
    public void setVerificationResult(String verificationResult) { this.verificationResult = verificationResult; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
