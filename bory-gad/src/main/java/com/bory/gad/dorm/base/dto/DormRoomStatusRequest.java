package com.bory.gad.dorm.base.dto;

/** 宿舍房间状态变更请求（AVAILABLE/MAINTENANCE/SUSPENDED/CLOSED，CLOSED 终态；FULL 由入住业务维护）。 */
public class DormRoomStatusRequest {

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
