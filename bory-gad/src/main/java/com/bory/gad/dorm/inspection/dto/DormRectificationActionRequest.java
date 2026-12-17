package com.bory.gad.dorm.inspection.dto;

/** 宿舍整改任务动作请求（标记逾期/恢复/验收/取消）。 */
public class DormRectificationActionRequest {

    private Long companyId;
    private String reason;
    private String changeReason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
