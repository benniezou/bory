package com.bory.gad.dorm.inspection.dto;

import java.util.List;

/** 宿舍检查结果明细整体替换请求（仅草稿检查记录可用）。 */
public class DormInspectionResultReplaceRequest {

    private Long companyId;
    private Long inspectionId;
    private List<DormInspectionResultRequest> items;
    private String reason;
    private String changeReason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getInspectionId() { return inspectionId; }
    public void setInspectionId(Long inspectionId) { this.inspectionId = inspectionId; }
    public List<DormInspectionResultRequest> getItems() { return items; }
    public void setItems(List<DormInspectionResultRequest> items) { this.items = items; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
