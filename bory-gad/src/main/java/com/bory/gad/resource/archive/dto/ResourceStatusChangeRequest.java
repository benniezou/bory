package com.bory.gad.resource.archive.dto;

/** 资源档案状态变更请求。 */
public class ResourceStatusChangeRequest {

    private String targetStatus;

    private String status;

    private String changeReason;

    private String reason;

    public String getTargetStatus() { return targetStatus; }
    public void setTargetStatus(String targetStatus) { this.targetStatus = targetStatus; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
