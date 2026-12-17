package com.bory.gad.canteen.base.dto;

/** 通用状态变更请求（targetStatus/status 二选一，reason/changeReason 二选一）。 */
public class CanteenStatusRequest {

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
