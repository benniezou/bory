package com.bory.gad.resource.allocation.dto;

/** 办公资源回收记录动作请求（驳回/取消）。 */
public class ResourceRecoveryActionRequest {

    private String changeReason;

    private String reason;

    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
