package com.bory.gad.resource.allocation.dto;

/** 办公资源正式分配关系动作请求（结束/撤回/过期）。 */
public class ResourceAllocationActionRequest {

    private String changeReason;

    private String reason;

    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
