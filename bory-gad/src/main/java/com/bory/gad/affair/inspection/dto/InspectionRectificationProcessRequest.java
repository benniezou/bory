package com.bory.gad.affair.inspection.dto;

import java.time.LocalDateTime;

/** 巡检整改开始处理请求（可调整责任人与期望完成时间）。 */
public class InspectionRectificationProcessRequest {

    private Long responsibleDepartmentId;

    private Long responsibleEmployeeId;

    private LocalDateTime expectedCompleteAt;

    public Long getResponsibleDepartmentId() { return responsibleDepartmentId; }
    public void setResponsibleDepartmentId(Long responsibleDepartmentId) { this.responsibleDepartmentId = responsibleDepartmentId; }
    public Long getResponsibleEmployeeId() { return responsibleEmployeeId; }
    public void setResponsibleEmployeeId(Long responsibleEmployeeId) { this.responsibleEmployeeId = responsibleEmployeeId; }
    public LocalDateTime getExpectedCompleteAt() { return expectedCompleteAt; }
    public void setExpectedCompleteAt(LocalDateTime expectedCompleteAt) { this.expectedCompleteAt = expectedCompleteAt; }
}
