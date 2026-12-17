package com.bory.gad.dorm.inspection.dto;

/** 宿舍检查计划状态变更请求（DRAFT/ACTIVE/SUSPENDED/CLOSED 流转，CLOSED 终态）。 */
public class DormInspectionPlanStatusRequest {

    private Long companyId;
    private String targetStatus;
    private String status;
    private String reason;
    private String changeReason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getTargetStatus() { return targetStatus; }
    public void setTargetStatus(String targetStatus) { this.targetStatus = targetStatus; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
