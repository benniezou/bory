package com.bory.pm.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;

import com.bory.common.annotation.Excel;
import com.bory.pm.domain.PmProjectTask;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 任务导出行
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmTaskExportVO
{
    @Excel(name = "任务编号", width = 18)
    private String taskNo;
    @Excel(name = "任务名称", width = 30)
    private String taskName;
    @Excel(name = "任务类型")
    private String taskType;
    @Excel(name = "任务状态")
    private String status;
    @Excel(name = "负责人ID")
    private Long ownerUserId;
    @Excel(name = "计划开始", width = 17, dateFormat = "yyyy-MM-dd HH:mm")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime plannedStartAt;
    @Excel(name = "计划结束", width = 17, dateFormat = "yyyy-MM-dd HH:mm")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime plannedEndAt;
    @Excel(name = "进度(%)")
    private BigDecimal progressPercent;
    @Excel(name = "预计工时")
    private BigDecimal estimatedHours;
    @Excel(name = "实际工时")
    private BigDecimal actualHours;

    public static PmTaskExportVO from(PmProjectTask task)
    {
        PmTaskExportVO vo = new PmTaskExportVO();
        vo.taskNo = task.getTaskNo();
        vo.taskName = task.getTaskName();
        vo.taskType = task.getTaskType();
        vo.status = task.getStatus();
        vo.ownerUserId = task.getOwnerUserId();
        vo.plannedStartAt = task.getPlannedStartAt();
        vo.plannedEndAt = task.getPlannedEndAt();
        vo.progressPercent = task.getProgressPercent();
        vo.estimatedHours = task.getEstimatedHours();
        vo.actualHours = task.getActualHours();
        return vo;
    }

    public String getTaskNo() { return taskNo; }
    public void setTaskNo(String taskNo) { this.taskNo = taskNo; }
    public String getTaskName() { return taskName; }
    public void setTaskName(String taskName) { this.taskName = taskName; }
    public String getTaskType() { return taskType; }
    public void setTaskType(String taskType) { this.taskType = taskType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getOwnerUserId() { return ownerUserId; }
    public void setOwnerUserId(Long ownerUserId) { this.ownerUserId = ownerUserId; }
    public LocalDateTime getPlannedStartAt() { return plannedStartAt; }
    public void setPlannedStartAt(LocalDateTime plannedStartAt) { this.plannedStartAt = plannedStartAt; }
    public LocalDateTime getPlannedEndAt() { return plannedEndAt; }
    public void setPlannedEndAt(LocalDateTime plannedEndAt) { this.plannedEndAt = plannedEndAt; }
    public BigDecimal getProgressPercent() { return progressPercent; }
    public void setProgressPercent(BigDecimal progressPercent) { this.progressPercent = progressPercent; }
    public BigDecimal getEstimatedHours() { return estimatedHours; }
    public void setEstimatedHours(BigDecimal estimatedHours) { this.estimatedHours = estimatedHours; }
    public BigDecimal getActualHours() { return actualHours; }
    public void setActualHours(BigDecimal actualHours) { this.actualHours = actualHours; }
}
