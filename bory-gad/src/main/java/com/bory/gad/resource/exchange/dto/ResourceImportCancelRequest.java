package com.bory.gad.resource.exchange.dto;

/** 办公资源导入批次取消请求。 */
public class ResourceImportCancelRequest {

    private String reason;

    private String changeReason;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
