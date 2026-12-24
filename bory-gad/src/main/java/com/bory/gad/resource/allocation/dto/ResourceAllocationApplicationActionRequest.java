package com.bory.gad.resource.allocation.dto;

/** 办公资源分配申请动作请求（撤回/取消）。 */
public class ResourceAllocationApplicationActionRequest {

    private String changeReason;

    private String reason;

    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
