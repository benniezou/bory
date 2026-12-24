package com.bory.gad.resource.usage.dto;

/**
 * 办公资源维护任务取消请求。
 */
public class ResourceMaintenanceActionRequest {

    private String reason;
    private String changeReason;

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public String getChangeReason() {
        return changeReason;
    }

    public void setChangeReason(String changeReason) {
        this.changeReason = changeReason;
    }
}
