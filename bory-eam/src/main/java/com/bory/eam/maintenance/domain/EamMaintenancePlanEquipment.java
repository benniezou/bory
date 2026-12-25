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

/** 统一巡检引擎表 eam_maintenance_plan_equipment 实体（由权威 DDL 生成，字段与列一一对应）。 */
@TableName("eam_maintenance_plan_equipment")
public class EamMaintenancePlanEquipment implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id; // 雪花主键
    @TableField("plan_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long planId; // 保养计划ID，eam_maintenance_plan.id
    @TableField("equipment_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long equipmentId; // 设备ID，md_equipment.id
    @TableField("equipment_code_snapshot")
    private String equipmentCodeSnapshot; // 设备编码快照
    @TableField("equipment_name_snapshot")
    private String equipmentNameSnapshot; // 设备名称快照
    @TableField("location_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long locationId; // 设备位置ID，site.id
    @TableField("last_maintenance_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastMaintenanceAt; // 上次保养时间
    @TableField("last_maintenance_run_hours")
    private BigDecimal lastMaintenanceRunHours; // 上次保养累计运行小时
    @TableField("last_maintenance_production_qty")
    private BigDecimal lastMaintenanceProductionQty; // 上次保养累计产量
    @TableField("next_due_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime nextDueAt; // 下次到期时间
    @TableField("next_due_run_hours")
    private BigDecimal nextDueRunHours; // 下次到期运行小时
    @TableField("next_due_production_qty")
    private BigDecimal nextDueProductionQty; // 下次到期产量
    @TableField("enabled")
    private Integer enabled; // 是否启用：0否1是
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

    public Long getPlanId() {
        return planId;
    }

    public void setPlanId(Long planId) {
        this.planId = planId;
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

    public Long getLocationId() {
        return locationId;
    }

    public void setLocationId(Long locationId) {
        this.locationId = locationId;
    }

    public LocalDateTime getLastMaintenanceAt() {
        return lastMaintenanceAt;
    }

    public void setLastMaintenanceAt(LocalDateTime lastMaintenanceAt) {
        this.lastMaintenanceAt = lastMaintenanceAt;
    }

    public BigDecimal getLastMaintenanceRunHours() {
        return lastMaintenanceRunHours;
    }

    public void setLastMaintenanceRunHours(BigDecimal lastMaintenanceRunHours) {
        this.lastMaintenanceRunHours = lastMaintenanceRunHours;
    }

    public BigDecimal getLastMaintenanceProductionQty() {
        return lastMaintenanceProductionQty;
    }

    public void setLastMaintenanceProductionQty(BigDecimal lastMaintenanceProductionQty) {
        this.lastMaintenanceProductionQty = lastMaintenanceProductionQty;
    }

    public LocalDateTime getNextDueAt() {
        return nextDueAt;
    }

    public void setNextDueAt(LocalDateTime nextDueAt) {
        this.nextDueAt = nextDueAt;
    }

    public BigDecimal getNextDueRunHours() {
        return nextDueRunHours;
    }

    public void setNextDueRunHours(BigDecimal nextDueRunHours) {
        this.nextDueRunHours = nextDueRunHours;
    }

    public BigDecimal getNextDueProductionQty() {
        return nextDueProductionQty;
    }

    public void setNextDueProductionQty(BigDecimal nextDueProductionQty) {
        this.nextDueProductionQty = nextDueProductionQty;
    }

    public Integer getEnabled() {
        return enabled;
    }

    public void setEnabled(Integer enabled) {
        this.enabled = enabled;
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
