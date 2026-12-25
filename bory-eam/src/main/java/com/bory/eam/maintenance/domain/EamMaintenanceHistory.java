package com.bory.eam.maintenance.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 统一巡检引擎表 eam_maintenance_history 实体（由权威 DDL 生成，字段与列一一对应）。 */
@TableName("eam_maintenance_history")
public class EamMaintenanceHistory implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id; // 雪花主键
    @TableField("equipment_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long equipmentId; // 设备ID，md_equipment.id
    @TableField("maintenance_task_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long maintenanceTaskId; // 保养工单ID，eam_maintenance_task.id
    @TableField("maintenance_record_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long maintenanceRecordId; // 保养记录ID，eam_maintenance_record.id
    @TableField("event_type")
    private String eventType; // 履历类型：MAINTENANCE/OVERHAUL
    @TableField("event_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime eventAt; // 事件时间
    @TableField("event_summary")
    private String eventSummary; // 事件摘要
    @TableField("standard_code_snapshot")
    private String standardCodeSnapshot; // 保养标准编码快照
    @TableField("standard_name_snapshot")
    private String standardNameSnapshot; // 保养标准名称快照
    @TableField("result_status")
    private String resultStatus; // 结果：PASS/FAIL/CONDITIONAL
    @TableField("cost_amount")
    private BigDecimal costAmount; // 成本金额
    @TableField("source_snapshot")
    private String sourceSnapshot; // 来源快照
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

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getEquipmentId() {
        return equipmentId;
    }

    public void setEquipmentId(Long equipmentId) {
        this.equipmentId = equipmentId;
    }

    public Long getMaintenanceTaskId() {
        return maintenanceTaskId;
    }

    public void setMaintenanceTaskId(Long maintenanceTaskId) {
        this.maintenanceTaskId = maintenanceTaskId;
    }

    public Long getMaintenanceRecordId() {
        return maintenanceRecordId;
    }

    public void setMaintenanceRecordId(Long maintenanceRecordId) {
        this.maintenanceRecordId = maintenanceRecordId;
    }

    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    public LocalDateTime getEventAt() {
        return eventAt;
    }

    public void setEventAt(LocalDateTime eventAt) {
        this.eventAt = eventAt;
    }

    public String getEventSummary() {
        return eventSummary;
    }

    public void setEventSummary(String eventSummary) {
        this.eventSummary = eventSummary;
    }

    public String getStandardCodeSnapshot() {
        return standardCodeSnapshot;
    }

    public void setStandardCodeSnapshot(String standardCodeSnapshot) {
        this.standardCodeSnapshot = standardCodeSnapshot;
    }

    public String getStandardNameSnapshot() {
        return standardNameSnapshot;
    }

    public void setStandardNameSnapshot(String standardNameSnapshot) {
        this.standardNameSnapshot = standardNameSnapshot;
    }

    public String getResultStatus() {
        return resultStatus;
    }

    public void setResultStatus(String resultStatus) {
        this.resultStatus = resultStatus;
    }

    public BigDecimal getCostAmount() {
        return costAmount;
    }

    public void setCostAmount(BigDecimal costAmount) {
        this.costAmount = costAmount;
    }

    public String getSourceSnapshot() {
        return sourceSnapshot;
    }

    public void setSourceSnapshot(String sourceSnapshot) {
        this.sourceSnapshot = sourceSnapshot;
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
}
