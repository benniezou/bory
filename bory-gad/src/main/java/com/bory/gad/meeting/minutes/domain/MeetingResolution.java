package com.bory.gad.meeting.minutes.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * GAD 会议决议事项（gad_meeting_resolution）。
 *
 * <p>决议编号由编号规则 GAD_MEETING_RESOLUTION（GAD-MRS）生成，禁止手工录入；
 * 属于任务跟踪记录而非审批工作流（05.7 #7）：OPEN/IN_PROGRESS/OVERDUE →(complete 完成确认) COMPLETED，
 * 每次进度更新写入 gad_meeting_resolution_tracking。
 */
@TableName("gad_meeting_resolution")
public class MeetingResolution implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("resolution_no")
    private String resolutionNo;

    @TableField("meeting_id")
    private Long meetingId;

    @TableField("minutes_id")
    private Long minutesId;

    @TableField("resolution_title")
    private String resolutionTitle;

    @TableField("resolution_content")
    private String resolutionContent;

    @TableField("responsible_employee_id")
    private Long responsibleEmployeeId;

    @TableField("responsible_dept_id")
    private Long responsibleDeptId;

    @TableField("planned_start_date")
    private LocalDate plannedStartDate;

    @TableField("due_date")
    private LocalDate dueDate;

    /** LOW/NORMAL/HIGH/URGENT */
    @TableField("priority")
    private String priority;

    /** OPEN/IN_PROGRESS/COMPLETED/OVERDUE/CANCELLED */
    @TableField("status")
    private String status;

    @TableField("progress_percent")
    private BigDecimal progressPercent;

    @TableField("completion_note")
    private String completionNote;

    @TableField("completed_at")
    private LocalDateTime completedAt;

    @TableField("confirmed_by")
    private Long confirmedBy;

    @TableField("confirmed_at")
    private LocalDateTime confirmedAt;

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
    public String getResolutionNo() { return resolutionNo; }
    public void setResolutionNo(String resolutionNo) { this.resolutionNo = resolutionNo; }
    public Long getMeetingId() { return meetingId; }
    public void setMeetingId(Long meetingId) { this.meetingId = meetingId; }
    public Long getMinutesId() { return minutesId; }
    public void setMinutesId(Long minutesId) { this.minutesId = minutesId; }
    public String getResolutionTitle() { return resolutionTitle; }
    public void setResolutionTitle(String resolutionTitle) { this.resolutionTitle = resolutionTitle; }
    public String getResolutionContent() { return resolutionContent; }
    public void setResolutionContent(String resolutionContent) { this.resolutionContent = resolutionContent; }
    public Long getResponsibleEmployeeId() { return responsibleEmployeeId; }
    public void setResponsibleEmployeeId(Long responsibleEmployeeId) { this.responsibleEmployeeId = responsibleEmployeeId; }
    public Long getResponsibleDeptId() { return responsibleDeptId; }
    public void setResponsibleDeptId(Long responsibleDeptId) { this.responsibleDeptId = responsibleDeptId; }
    public LocalDate getPlannedStartDate() { return plannedStartDate; }
    public void setPlannedStartDate(LocalDate plannedStartDate) { this.plannedStartDate = plannedStartDate; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public BigDecimal getProgressPercent() { return progressPercent; }
    public void setProgressPercent(BigDecimal progressPercent) { this.progressPercent = progressPercent; }
    public String getCompletionNote() { return completionNote; }
    public void setCompletionNote(String completionNote) { this.completionNote = completionNote; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public Long getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(Long confirmedBy) { this.confirmedBy = confirmedBy; }
    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
