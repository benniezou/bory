package com.bory.pm.domain;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Date;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 项目任务执行履历
 *
 * @author bory
 * @date 2026-12-08
 */
@TableName("pm_project_task_log")
public class PmProjectTaskLog {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    @TableField("project_id")
    private Long projectId;
    @TableField("task_id")
    private Long taskId;
    /** CREATE/START/PROGRESS/BLOCK/RESUME/COMPLETE/REOPEN/ASSIGN/EDIT */
    @TableField("action_code")
    private String actionCode;
    @TableField("from_status")
    private String fromStatus;
    @TableField("to_status")
    private String toStatus;
    @TableField("from_progress")
    private BigDecimal fromProgress;
    @TableField("to_progress")
    private BigDecimal toProgress;
    @TableField("action_remark")
    private String actionRemark;
    @TableField("operator_user_id")
    private Long operatorUserId;
    @TableField("operated_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime operatedAt;
    @TableField("trace_id")
    private String traceId;
    @TableField(value = "create_by", fill = FieldFill.INSERT)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Date gmtCreate;
    @TableLogic(value = "0", delval = "2")
    @TableField("is_deleted")
    private Integer isDeleted;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public String getActionCode() { return actionCode; }
    public void setActionCode(String actionCode) { this.actionCode = actionCode; }
    public String getFromStatus() { return fromStatus; }
    public void setFromStatus(String fromStatus) { this.fromStatus = fromStatus; }
    public String getToStatus() { return toStatus; }
    public void setToStatus(String toStatus) { this.toStatus = toStatus; }
    public BigDecimal getFromProgress() { return fromProgress; }
    public void setFromProgress(BigDecimal fromProgress) { this.fromProgress = fromProgress; }
    public BigDecimal getToProgress() { return toProgress; }
    public void setToProgress(BigDecimal toProgress) { this.toProgress = toProgress; }
    public String getActionRemark() { return actionRemark; }
    public void setActionRemark(String actionRemark) { this.actionRemark = actionRemark; }
    public Long getOperatorUserId() { return operatorUserId; }
    public void setOperatorUserId(Long operatorUserId) { this.operatorUserId = operatorUserId; }
    public LocalDateTime getOperatedAt() { return operatedAt; }
    public void setOperatedAt(LocalDateTime operatedAt) { this.operatedAt = operatedAt; }
    public String getTraceId() { return traceId; }
    public void setTraceId(String traceId) { this.traceId = traceId; }
    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    public Date getGmtCreate() { return gmtCreate; }
    public void setGmtCreate(Date gmtCreate) { this.gmtCreate = gmtCreate; }
    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
}
