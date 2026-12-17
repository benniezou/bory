package com.bory.gad.dorm.inspection.dto;

/** 宿舍整改任务完成请求（OPEN/IN_PROGRESS/OVERDUE→COMPLETED，完成说明必填）。 */
public class DormRectificationCompleteRequest {

    private Long companyId;
    private String completionNote;
    private String reason;
    private String changeReason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getCompletionNote() { return completionNote; }
    public void setCompletionNote(String completionNote) { this.completionNote = completionNote; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
