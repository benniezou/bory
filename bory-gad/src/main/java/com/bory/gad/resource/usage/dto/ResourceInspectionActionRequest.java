package com.bory.gad.resource.usage.dto;

/**
 * 办公资源检查记录取消请求（原因可选）。
 */
public class ResourceInspectionActionRequest {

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
