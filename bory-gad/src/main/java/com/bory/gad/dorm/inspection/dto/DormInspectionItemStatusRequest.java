package com.bory.gad.dorm.inspection.dto;

/** 宿舍检查项目状态变更请求（ACTIVE↔INACTIVE）。 */
public class DormInspectionItemStatusRequest {

    private String targetStatus;
    private String status;
    private String reason;
    private String changeReason;

    public String getTargetStatus() { return targetStatus; }
    public void setTargetStatus(String targetStatus) { this.targetStatus = targetStatus; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
