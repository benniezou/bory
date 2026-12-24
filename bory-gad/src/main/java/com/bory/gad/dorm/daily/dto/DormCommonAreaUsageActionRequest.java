package com.bory.gad.dorm.daily.dto;

/** 宿舍公共区域使用记录通用动作请求（确认/拒绝/取消共用）。 */
public class DormCommonAreaUsageActionRequest {

    private String reason;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
