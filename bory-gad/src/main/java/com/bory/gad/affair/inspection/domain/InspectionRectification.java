package com.bory.gad.affair.inspection.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 行政巡检整改记录（表 gad_admin_inspection_rectification，GAD-09 批次2B）。
 *
 * <p>rectification_status：OPEN → PROCESSING → WAITING_RECHECK →（复查 PASS）COMPLETED /（复查 FAIL）PROCESSING；
 * OPEN/PROCESSING/WAITING_RECHECK → CANCELLED。整改必须经他人复查，不得自动关闭。
 * 同公司下 rectification_no 唯一。
 */
@TableName("gad_admin_inspection_rectification")
public class InspectionRectification implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("rectification_no")
    private String rectificationNo;

    @TableField("inspection_result_id")
    private Long inspectionResultId;

    @TableField("rectification_description")
    private String rectificationDescription;

    @TableField("responsible_department_id")
    private Long responsibleDepartmentId;

    @TableField("responsible_employee_id")
    private Long responsibleEmployeeId;

    @TableField("expected_complete_at")
    private LocalDateTime expectedCompleteAt;

    @TableField("rectification_status")
    private String rectificationStatus;

    @TableField("completed_at")
    private LocalDateTime completedAt;

    @TableField("completion_description")
    private String completionDescription;

    @TableField("rechecked_by")
    private Long recheckedBy;

    @TableField("rechecked_at")
    private LocalDateTime recheckedAt;

    @TableField("recheck_result")
    private String recheckResult;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getRectificationNo() { return rectificationNo; }
    public void setRectificationNo(String rectificationNo) { this.rectificationNo = rectificationNo; }
    public Long getInspectionResultId() { return inspectionResultId; }
    public void setInspectionResultId(Long inspectionResultId) { this.inspectionResultId = inspectionResultId; }
    public String getRectificationDescription() { return rectificationDescription; }
    public void setRectificationDescription(String rectificationDescription) { this.rectificationDescription = rectificationDescription; }
    public Long getResponsibleDepartmentId() { return responsibleDepartmentId; }
    public void setResponsibleDepartmentId(Long responsibleDepartmentId) { this.responsibleDepartmentId = responsibleDepartmentId; }
    public Long getResponsibleEmployeeId() { return responsibleEmployeeId; }
    public void setResponsibleEmployeeId(Long responsibleEmployeeId) { this.responsibleEmployeeId = responsibleEmployeeId; }
    public LocalDateTime getExpectedCompleteAt() { return expectedCompleteAt; }
    public void setExpectedCompleteAt(LocalDateTime expectedCompleteAt) { this.expectedCompleteAt = expectedCompleteAt; }
    public String getRectificationStatus() { return rectificationStatus; }
    public void setRectificationStatus(String rectificationStatus) { this.rectificationStatus = rectificationStatus; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public String getCompletionDescription() { return completionDescription; }
    public void setCompletionDescription(String completionDescription) { this.completionDescription = completionDescription; }
    public Long getRecheckedBy() { return recheckedBy; }
    public void setRecheckedBy(Long recheckedBy) { this.recheckedBy = recheckedBy; }
    public LocalDateTime getRecheckedAt() { return recheckedAt; }
    public void setRecheckedAt(LocalDateTime recheckedAt) { this.recheckedAt = recheckedAt; }
    public String getRecheckResult() { return recheckResult; }
    public void setRecheckResult(String recheckResult) { this.recheckResult = recheckResult; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
