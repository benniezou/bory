package com.bory.gad.dorm.inspection.dto;

import java.time.LocalDate;

/** 宿舍整改任务新增/修改。 */
public class DormRectificationUpsertRequest {

    private Long id;
    private Long companyId;
    private String rectificationNo;
    private Long inspectionId;
    private Long inspectionResultId;
    private Long buildingId;
    private Long roomId;
    private String issueDescription;
    private String correctiveAction;
    private Long responsibleEmployeeId;
    private LocalDate dueDate;
    private String reason;
    private String changeReason;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getRectificationNo() { return rectificationNo; }
    public void setRectificationNo(String rectificationNo) { this.rectificationNo = rectificationNo; }
    public Long getInspectionId() { return inspectionId; }
    public void setInspectionId(Long inspectionId) { this.inspectionId = inspectionId; }
    public Long getInspectionResultId() { return inspectionResultId; }
    public void setInspectionResultId(Long inspectionResultId) { this.inspectionResultId = inspectionResultId; }
    public Long getBuildingId() { return buildingId; }
    public void setBuildingId(Long buildingId) { this.buildingId = buildingId; }
    public Long getRoomId() { return roomId; }
    public void setRoomId(Long roomId) { this.roomId = roomId; }
    public String getIssueDescription() { return issueDescription; }
    public void setIssueDescription(String issueDescription) { this.issueDescription = issueDescription; }
    public String getCorrectiveAction() { return correctiveAction; }
    public void setCorrectiveAction(String correctiveAction) { this.correctiveAction = correctiveAction; }
    public Long getResponsibleEmployeeId() { return responsibleEmployeeId; }
    public void setResponsibleEmployeeId(Long responsibleEmployeeId) { this.responsibleEmployeeId = responsibleEmployeeId; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
