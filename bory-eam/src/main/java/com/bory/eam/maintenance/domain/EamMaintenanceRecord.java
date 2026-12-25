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

/** 统一巡检引擎表 eam_maintenance_record 实体（由权威 DDL 生成，字段与列一一对应）。 */
@TableName("eam_maintenance_record")
public class EamMaintenanceRecord implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id; // 雪花主键
    @TableField("maintenance_task_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long maintenanceTaskId; // 保养工单ID，eam_maintenance_task.id
    @TableField("equipment_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long equipmentId; // 设备ID，md_equipment.id
    @TableField("maintenance_type")
    private String maintenanceType; // 保养类型：ROUTINE/PREVENTIVE/OVERHAUL
    @TableField("completed_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime completedAt; // 完成时间
    @TableField("result_status")
    private String resultStatus; // 结果：PASS/FAIL/CONDITIONAL
    @TableField("actual_run_hours")
    private BigDecimal actualRunHours; // 实际运行小时
    @TableField("actual_production_qty")
    private BigDecimal actualProductionQty; // 实际产量
    @TableField("downtime_minutes")
    private Integer downtimeMinutes; // 停机分钟数
    @TableField("findings")
    private String findings; // 保养发现
    @TableField("follow_up_required")
    private Integer followUpRequired; // 是否需要后续整改：0否1是
    @TableField("follow_up_rectification_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long followUpRectificationId; // 后续整改ID，insp_rectification.id
    @TableField("total_material_cost")
    private BigDecimal totalMaterialCost; // 物料成本合计
    @TableField("total_labor_cost")
    private BigDecimal totalLaborCost; // 人工成本合计
    @TableField("total_cost")
    private BigDecimal totalCost; // 总成本
    @TableField("executor_summary")
    private String executorSummary; // 执行人汇总
    @TableField("accepted_by")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long acceptedBy; // 验收人ID
    @TableField("accepted_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime acceptedAt; // 验收时间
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

    public Long getMaintenanceTaskId() {
        return maintenanceTaskId;
    }

    public void setMaintenanceTaskId(Long maintenanceTaskId) {
        this.maintenanceTaskId = maintenanceTaskId;
    }

    public Long getEquipmentId() {
        return equipmentId;
    }

    public void setEquipmentId(Long equipmentId) {
        this.equipmentId = equipmentId;
    }

    public String getMaintenanceType() {
        return maintenanceType;
    }

    public void setMaintenanceType(String maintenanceType) {
        this.maintenanceType = maintenanceType;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }

    public String getResultStatus() {
        return resultStatus;
    }

    public void setResultStatus(String resultStatus) {
        this.resultStatus = resultStatus;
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

    public Integer getDowntimeMinutes() {
        return downtimeMinutes;
    }

    public void setDowntimeMinutes(Integer downtimeMinutes) {
        this.downtimeMinutes = downtimeMinutes;
    }

    public String getFindings() {
        return findings;
    }

    public void setFindings(String findings) {
        this.findings = findings;
    }

    public Integer getFollowUpRequired() {
        return followUpRequired;
    }

    public void setFollowUpRequired(Integer followUpRequired) {
        this.followUpRequired = followUpRequired;
    }

    public Long getFollowUpRectificationId() {
        return followUpRectificationId;
    }

    public void setFollowUpRectificationId(Long followUpRectificationId) {
        this.followUpRectificationId = followUpRectificationId;
    }

    public BigDecimal getTotalMaterialCost() {
        return totalMaterialCost;
    }

    public void setTotalMaterialCost(BigDecimal totalMaterialCost) {
        this.totalMaterialCost = totalMaterialCost;
    }

    public BigDecimal getTotalLaborCost() {
        return totalLaborCost;
    }

    public void setTotalLaborCost(BigDecimal totalLaborCost) {
        this.totalLaborCost = totalLaborCost;
    }

    public BigDecimal getTotalCost() {
        return totalCost;
    }

    public void setTotalCost(BigDecimal totalCost) {
        this.totalCost = totalCost;
    }

    public String getExecutorSummary() {
        return executorSummary;
    }

    public void setExecutorSummary(String executorSummary) {
        this.executorSummary = executorSummary;
    }

    public Long getAcceptedBy() {
        return acceptedBy;
    }

    public void setAcceptedBy(Long acceptedBy) {
        this.acceptedBy = acceptedBy;
    }

    public LocalDateTime getAcceptedAt() {
        return acceptedAt;
    }

    public void setAcceptedAt(LocalDateTime acceptedAt) {
        this.acceptedAt = acceptedAt;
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
