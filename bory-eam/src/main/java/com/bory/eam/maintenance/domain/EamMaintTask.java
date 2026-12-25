package com.bory.eam.maintenance.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 统一巡检引擎表 eam_maintenance_task 实体（由权威 DDL 生成，字段与列一一对应）。 */
@TableName("eam_maintenance_task")
public class EamMaintTask implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id; // 雪花主键
    @TableField("task_code")
    private String taskCode; // 保养工单号
    @TableField("plan_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long planId; // 保养计划ID，eam_maintenance_plan.id
    @TableField("plan_equipment_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long planEquipmentId; // 计划设备ID，eam_maintenance_plan_equipment.id
    @TableField("standard_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long standardId; // 保养标准ID，eam_maintenance_standard.id
    @TableField("standard_version")
    private Integer standardVersion; // 保养标准版本号快照
    @TableField("template_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long templateId; // 共享检查模板ID，insp_template.id
    @TableField("template_version_no")
    private Integer templateVersionNo; // 模板版本号快照
    @TableField("equipment_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long equipmentId; // 设备ID，md_equipment.id
    @TableField("equipment_code_snapshot")
    private String equipmentCodeSnapshot; // 设备编码快照
    @TableField("equipment_name_snapshot")
    private String equipmentNameSnapshot; // 设备名称快照
    @TableField("equipment_location_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long equipmentLocationId; // 设备位置ID，site.id
    @TableField("equipment_snapshot")
    private String equipmentSnapshot; // 设备快照JSON
    @TableField("maintenance_type")
    private String maintenanceType; // 保养类型：ROUTINE/PREVENTIVE/OVERHAUL
    @TableField("trigger_source")
    private String triggerSource; // 触发来源：CALENDAR/RUN_HOURS/PRODUCTION_QTY/MANUAL
    @TableField("trigger_value_snapshot")
    private String triggerValueSnapshot; // 触发值快照
    @TableField("assigned_user_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long assignedUserId; // 执行人ID
    @TableField("assigned_user_name_snapshot")
    private String assignedUserNameSnapshot; // 执行人姓名快照
    @TableField("planned_start_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime plannedStartAt; // 计划开始时间
    @TableField("planned_finish_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime plannedFinishAt; // 计划完成时间
    @TableField("is_overdue")
    private Integer isOverdue; // 是否逾期：0否1是
    @TableField("overdue_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime overdueAt; // 首次逾期时间
    @TableField("overdue_minutes")
    private Long overdueMinutes; // 逾期分钟数
    @TableField("actual_start_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime actualStartAt; // 实际开始时间
    @TableField("actual_finish_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime actualFinishAt; // 实际完成时间
    @TableField("task_status")
    private String taskStatus; // 状态：PENDING/IN_PROGRESS/PENDING_ACCEPTANCE/COMPLETED/CANCELLE
    @TableField("require_shutdown")
    private Integer requireShutdown; // 是否要求停机：0否1是
    @TableField("shutdown_started_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime shutdownStartedAt; // 停机开始时间
    @TableField("shutdown_finished_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime shutdownFinishedAt; // 停机结束时间
    @TableField("actual_run_hours")
    private BigDecimal actualRunHours; // 实际运行小时
    @TableField("actual_production_qty")
    private BigDecimal actualProductionQty; // 实际产量
    @TableField("acceptance_inspection_task_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long acceptanceInspectionTaskId; // 仅关联验收检查任务，insp_task.id
    @TableField("generation_key")
    private String generationKey; // 幂等键：计划任务GEN:planEquipmentId:dueAt:slot；手动任务MANUAL:UUID
    @TableField("task_snapshot")
    private String taskSnapshot; // 计划/标准生成时配置快照
    @TableField("work_summary")
    private String workSummary; // 作业总结
    @TableField("acceptance_user_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long acceptanceUserId; // 验收人ID
    @TableField("acceptance_user_name_snapshot")
    private String acceptanceUserNameSnapshot; // 验收人姓名快照
    @TableField("accepted_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime acceptedAt; // 验收时间
    @TableField("cancel_reason")
    private String cancelReason; // 取消原因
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

    public Long getPlanId() {
        return planId;
    }

    public void setPlanId(Long planId) {
        this.planId = planId;
    }

    public Long getPlanEquipmentId() {
        return planEquipmentId;
    }

    public void setPlanEquipmentId(Long planEquipmentId) {
        this.planEquipmentId = planEquipmentId;
    }

    public Long getStandardId() {
        return standardId;
    }

    public void setStandardId(Long standardId) {
        this.standardId = standardId;
    }

    public Integer getStandardVersion() {
        return standardVersion;
    }

    public void setStandardVersion(Integer standardVersion) {
        this.standardVersion = standardVersion;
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

    public Long getEquipmentId() {
        return equipmentId;
    }

    public void setEquipmentId(Long equipmentId) {
        this.equipmentId = equipmentId;
    }

    public String getEquipmentCodeSnapshot() {
        return equipmentCodeSnapshot;
    }

    public void setEquipmentCodeSnapshot(String equipmentCodeSnapshot) {
        this.equipmentCodeSnapshot = equipmentCodeSnapshot;
    }

    public String getEquipmentNameSnapshot() {
        return equipmentNameSnapshot;
    }

    public void setEquipmentNameSnapshot(String equipmentNameSnapshot) {
        this.equipmentNameSnapshot = equipmentNameSnapshot;
    }

    public Long getEquipmentLocationId() {
        return equipmentLocationId;
    }

    public void setEquipmentLocationId(Long equipmentLocationId) {
        this.equipmentLocationId = equipmentLocationId;
    }

    public String getEquipmentSnapshot() {
        return equipmentSnapshot;
    }

    public void setEquipmentSnapshot(String equipmentSnapshot) {
        this.equipmentSnapshot = equipmentSnapshot;
    }

    public String getMaintenanceType() {
        return maintenanceType;
    }

    public void setMaintenanceType(String maintenanceType) {
        this.maintenanceType = maintenanceType;
    }

    public String getTriggerSource() {
        return triggerSource;
    }

    public void setTriggerSource(String triggerSource) {
        this.triggerSource = triggerSource;
    }

    public String getTriggerValueSnapshot() {
        return triggerValueSnapshot;
    }

    public void setTriggerValueSnapshot(String triggerValueSnapshot) {
        this.triggerValueSnapshot = triggerValueSnapshot;
    }

    public Long getAssignedUserId() {
        return assignedUserId;
    }

    public void setAssignedUserId(Long assignedUserId) {
        this.assignedUserId = assignedUserId;
    }

    public String getAssignedUserNameSnapshot() {
        return assignedUserNameSnapshot;
    }

    public void setAssignedUserNameSnapshot(String assignedUserNameSnapshot) {
        this.assignedUserNameSnapshot = assignedUserNameSnapshot;
    }

    public LocalDateTime getPlannedStartAt() {
        return plannedStartAt;
    }

    public void setPlannedStartAt(LocalDateTime plannedStartAt) {
        this.plannedStartAt = plannedStartAt;
    }

    public LocalDateTime getPlannedFinishAt() {
        return plannedFinishAt;
    }

    public void setPlannedFinishAt(LocalDateTime plannedFinishAt) {
        this.plannedFinishAt = plannedFinishAt;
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

    public LocalDateTime getActualStartAt() {
        return actualStartAt;
    }

    public void setActualStartAt(LocalDateTime actualStartAt) {
        this.actualStartAt = actualStartAt;
    }

    public LocalDateTime getActualFinishAt() {
        return actualFinishAt;
    }

    public void setActualFinishAt(LocalDateTime actualFinishAt) {
        this.actualFinishAt = actualFinishAt;
    }

    public String getTaskStatus() {
        return taskStatus;
    }

    public void setTaskStatus(String taskStatus) {
        this.taskStatus = taskStatus;
    }

    public Integer getRequireShutdown() {
        return requireShutdown;
    }

    public void setRequireShutdown(Integer requireShutdown) {
        this.requireShutdown = requireShutdown;
    }

    public LocalDateTime getShutdownStartedAt() {
        return shutdownStartedAt;
    }

    public void setShutdownStartedAt(LocalDateTime shutdownStartedAt) {
        this.shutdownStartedAt = shutdownStartedAt;
    }

    public LocalDateTime getShutdownFinishedAt() {
        return shutdownFinishedAt;
    }

    public void setShutdownFinishedAt(LocalDateTime shutdownFinishedAt) {
        this.shutdownFinishedAt = shutdownFinishedAt;
    }

    public BigDecimal getActualRunHours() {
        return actualRunHours;
    }

    public void setActualRunHours(BigDecimal actualRunHours) {
        this.actualRunHours = actualRunHours;
    }

    public BigDecimal getActualProductionQty() {
        return actualProductionQty;
    }

    public void setActualProductionQty(BigDecimal actualProductionQty) {
        this.actualProductionQty = actualProductionQty;
    }

    public Long getAcceptanceInspectionTaskId() {
        return acceptanceInspectionTaskId;
    }

    public void setAcceptanceInspectionTaskId(Long acceptanceInspectionTaskId) {
        this.acceptanceInspectionTaskId = acceptanceInspectionTaskId;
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

    public String getWorkSummary() {
        return workSummary;
    }

    public void setWorkSummary(String workSummary) {
        this.workSummary = workSummary;
    }

    public Long getAcceptanceUserId() {
        return acceptanceUserId;
    }

    public void setAcceptanceUserId(Long acceptanceUserId) {
        this.acceptanceUserId = acceptanceUserId;
    }

    public String getAcceptanceUserNameSnapshot() {
        return acceptanceUserNameSnapshot;
    }

    public void setAcceptanceUserNameSnapshot(String acceptanceUserNameSnapshot) {
        this.acceptanceUserNameSnapshot = acceptanceUserNameSnapshot;
    }

    public LocalDateTime getAcceptedAt() {
        return acceptedAt;
    }

    public void setAcceptedAt(LocalDateTime acceptedAt) {
        this.acceptedAt = acceptedAt;
    }

    public String getCancelReason() {
        return cancelReason;
    }

    public void setCancelReason(String cancelReason) {
        this.cancelReason = cancelReason;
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
