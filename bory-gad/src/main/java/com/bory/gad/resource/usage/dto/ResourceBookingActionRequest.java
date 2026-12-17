package com.bory.gad.resource.usage.dto;

/**
 * 共享资源预约驳回/取消请求（原因字段兼容 reason/changeReason/cancelReason）。
 */
public class ResourceBookingActionRequest {

    private String reason;
    private String changeReason;
    private String cancelReason;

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

    public String getCancelReason() {
        return cancelReason;
    }

    public void setCancelReason(String cancelReason) {
        this.cancelReason = cancelReason;
    }
}
