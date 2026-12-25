package com.bory.eam.inspection.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 统一巡检引擎表 insp_task 实体（由权威 DDL 生成，字段与列一一对应）。 */
@TableName("insp_task")
public class InspTask implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id; // 雪花主键
    @TableField("task_code")
    private String taskCode; // 任务编号
    @TableField("business_domain")
    private String businessDomain; // 业务域：ADM/EAM
    @TableField("item_usage")
    private String itemUsage; // 用途：INSPECTION/SPECIAL
    @TableField("plan_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long planId; // 计划ID，insp_plan.id；手动任务为空
    @TableField("plan_object_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long planObjectId; // 计划对象ID，insp_plan_object.id；手动任务为空
    @TableField("object_type")
    private String objectType; // 对象类型：LOCATION→site.id / EQUIPMENT→md_equipment.id
    @TableField("object_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long objectId; // 对象ID：LOCATION=site.id；EQUIPMENT=md_equipment.id
    @TableField("object_code_snapshot")
    private String objectCodeSnapshot; // 对象编码快照
    @TableField("object_name_snapshot")
    private String objectNameSnapshot; // 对象名称快照
    @TableField("object_location_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long objectLocationId; // 对象所在地点ID，site.id
    @TableField("object_snapshot")
    private String objectSnapshot; // 对象快照JSON
    @TableField("template_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long templateId; // 模板ID，insp_template.id
    @TableField("template_version_no")
    private Integer templateVersionNo; // 模板版本号快照
    @TableField("assignee_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long assigneeId; // 执行人ID
    @TableField("assignee_name_snapshot")
    private String assigneeNameSnapshot; // 执行人姓名快照
    @TableField("department_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long departmentId; // 执行部门ID
    @TableField("department_name_snapshot")
    private String departmentNameSnapshot; // 执行部门名称快照
    @TableField("scheduled_date")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate scheduledDate; // 计划执行日期
    @TableField("scheduled_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime scheduledAt; // 计划执行时间
    @TableField("due_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime dueAt; // 截止时间
    @TableField("execution_slot")
    private String executionSlot; // 执行槽位
    @TableField("task_status")
    private String taskStatus; // 状态：PENDING/IN_PROGRESS/PENDING_ACCEPTANCE/COMPLETED/CANCELLE
    @TableField("is_overdue")
    private Integer isOverdue; // 是否逾期：0否1是
    @TableField("overdue_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime overdueAt; // 首次逾期时间
    @TableField("overdue_minutes")
    private Long overdueMinutes; // 逾期分钟数
    @TableField("started_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startedAt; // 开始执行时间
    @TableField("submitted_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime submittedAt; // 提交完成时间
    @TableField("completed_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime completedAt; // 最终完成时间
    @TableField("cancelled_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime cancelledAt; // 取消时间
    @TableField("cancel_reason")
    private String cancelReason; // 取消原因
    @TableField("generation_key")
    private String generationKey; // 幂等键：计划任务GEN:planId:planObjectId:date:slot；手动任务MANUAL:UUID
    @TableField("task_snapshot")
    private String taskSnapshot; // 任务生成时配置快照
    @TableField("submit_version")
    private Integer submitVersion; // 提交版本
    @TableField("remark")
    private String remark; // 备注
    @TableField("create_by")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long createBy; // 创建人ID
    @TableField("create_time")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime; // 创建时间
    @TableField("update_by")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long updateBy; // 更新人ID
    @TableField("update_time")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime; // 更新时间
    @TableField("del_flag")
    @TableLogic(value = "0", delval = "2")
    private String delFlag; // 删除标志

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTaskCode() {
        return taskCode;
    }

    public void setTaskCode(String taskCode) {
        this.taskCode = taskCode;
    }

    public String getBusinessDomain() {
        return businessDomain;
    }

    public void setBusinessDomain(String businessDomain) {
        this.businessDomain = businessDomain;
    }

    public String getItemUsage() {
        return itemUsage;
    }

    public void setItemUsage(String itemUsage) {
        this.itemUsage = itemUsage;
    }

    public Long getPlanId() {
        return planId;
    }

    public void setPlanId(Long planId) {
        this.planId = planId;
    }

    public Long getPlanObjectId() {
        return planObjectId;
    }

    public void setPlanObjectId(Long planObjectId) {
        this.planObjectId = planObjectId;
    }

    public String getObjectType() {
        return objectType;
    }

    public void setObjectType(String objectType) {
        this.objectType = objectType;
    }

    public Long getObjectId() {
        return objectId;
    }

    public void setObjectId(Long objectId) {
        this.objectId = objectId;
    }

    public String getObjectCodeSnapshot() {
        return objectCodeSnapshot;
    }

    public void setObjectCodeSnapshot(String objectCodeSnapshot) {
        this.objectCodeSnapshot = objectCodeSnapshot;
    }

    public String getObjectNameSnapshot() {
        return objectNameSnapshot;
    }

    public void setObjectNameSnapshot(String objectNameSnapshot) {
        this.objectNameSnapshot = objectNameSnapshot;
    }

    public Long getObjectLocationId() {
        return objectLocationId;
    }

    public void setObjectLocationId(Long objectLocationId) {
        this.objectLocationId = objectLocationId;
    }

    public String getObjectSnapshot() {
        return objectSnapshot;
    }

    public void setObjectSnapshot(String objectSnapshot) {
        this.objectSnapshot = objectSnapshot;
    }

    public Long getTemplateId() {
        return templateId;
    }

    public void setTemplateId(Long templateId) {
        this.templateId = templateId;
    }

    public Integer getTemplateVersionNo() {
        return templateVersionNo;
    }

    public void setTemplateVersionNo(Integer templateVersionNo) {
        this.templateVersionNo = templateVersionNo;
    }

    public Long getAssigneeId() {
        return assigneeId;
    }

    public void setAssigneeId(Long assigneeId) {
        this.assigneeId = assigneeId;
    }

    public String getAssigneeNameSnapshot() {
        return assigneeNameSnapshot;
    }

    public void setAssigneeNameSnapshot(String assigneeNameSnapshot) {
        this.assigneeNameSnapshot = assigneeNameSnapshot;
    }

    public Long getDepartmentId() {
        return departmentId;
    }

    public void setDepartmentId(Long departmentId) {
        this.departmentId = departmentId;
    }

    public String getDepartmentNameSnapshot() {
        return departmentNameSnapshot;
    }

    public void setDepartmentNameSnapshot(String departmentNameSnapshot) {
        this.departmentNameSnapshot = departmentNameSnapshot;
    }

    public LocalDate getScheduledDate() {
        return scheduledDate;
    }

    public void setScheduledDate(LocalDate scheduledDate) {
        this.scheduledDate = scheduledDate;
    }

    public LocalDateTime getScheduledAt() {
        return scheduledAt;
    }

    public void setScheduledAt(LocalDateTime scheduledAt) {
        this.scheduledAt = scheduledAt;
    }

    public LocalDateTime getDueAt() {
        return dueAt;
    }

    public void setDueAt(LocalDateTime dueAt) {
        this.dueAt = dueAt;
    }

    public String getExecutionSlot() {
        return executionSlot;
    }

    public void setExecutionSlot(String executionSlot) {
        this.executionSlot = executionSlot;
    }

    public String getTaskStatus() {
        return taskStatus;
    }

    public void setTaskStatus(String taskStatus) {
        this.taskStatus = taskStatus;
    }

    public Integer getIsOverdue() {
        return isOverdue;
    }

    public void setIsOverdue(Integer isOverdue) {
        this.isOverdue = isOverdue;
    }

    public LocalDateTime getOverdueAt() {
        return overdueAt;
    }

    public void setOverdueAt(LocalDateTime overdueAt) {
        this.overdueAt = overdueAt;
    }

    public Long getOverdueMinutes() {
        return overdueMinutes;
    }

    public void setOverdueMinutes(Long overdueMinutes) {
        this.overdueMinutes = overdueMinutes;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(LocalDateTime startedAt) {
        this.startedAt = startedAt;
    }

    public LocalDateTime getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(LocalDateTime submittedAt) {
        this.submittedAt = submittedAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }

    public LocalDateTime getCancelledAt() {
        return cancelledAt;
    }

    public void setCancelledAt(LocalDateTime cancelledAt) {
        this.cancelledAt = cancelledAt;
    }

    public String getCancelReason() {
        return cancelReason;
    }

    public void setCancelReason(String cancelReason) {
        this.cancelReason = cancelReason;
    }

    public String getGenerationKey() {
        return generationKey;
    }

    public void setGenerationKey(String generationKey) {
        this.generationKey = generationKey;
    }

    public String getTaskSnapshot() {
        return taskSnapshot;
    }

    public void setTaskSnapshot(String taskSnapshot) {
        this.taskSnapshot = taskSnapshot;
    }

    public Integer getSubmitVersion() {
        return submitVersion;
    }

    public void setSubmitVersion(Integer submitVersion) {
        this.submitVersion = submitVersion;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    public Long getCreateBy() {
        return createBy;
    }

    public void setCreateBy(Long createBy) {
        this.createBy = createBy;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public Long getUpdateBy() {
        return updateBy;
    }

    public void setUpdateBy(Long updateBy) {
        this.updateBy = updateBy;
    }

    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }

    public String getDelFlag() {
        return delFlag;
    }

    public void setDelFlag(String delFlag) {
        this.delFlag = delFlag;
    }
}
