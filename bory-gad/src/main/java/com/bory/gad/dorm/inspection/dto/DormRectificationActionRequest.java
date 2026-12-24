package com.bory.gad.dorm.inspection.dto;

/** 宿舍整改任务动作请求（标记逾期/恢复/验收/取消）。 */
public class DormRectificationActionRequest {

    private String reason;
    private String changeReason;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
