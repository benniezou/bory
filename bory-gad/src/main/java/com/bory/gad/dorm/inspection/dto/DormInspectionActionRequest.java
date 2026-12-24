package com.bory.gad.dorm.inspection.dto;

/** 宿舍检查记录动作请求（完成/复核/取消）。 */
public class DormInspectionActionRequest {

    private String reason;
    private String changeReason;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
