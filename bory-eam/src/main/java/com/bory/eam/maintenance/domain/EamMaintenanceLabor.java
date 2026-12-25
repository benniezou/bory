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

/** 统一巡检引擎表 eam_maintenance_labor 实体（由权威 DDL 生成，字段与列一一对应）。 */
@TableName("eam_maintenance_labor")
public class EamMaintenanceLabor implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id; // 雪花主键
    @TableField("maintenance_task_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long maintenanceTaskId; // 保养工单ID，eam_maintenance_task.id
    @TableField("employee_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long employeeId; // 员工ID
    @TableField("employee_name_snapshot")
    private String employeeNameSnapshot; // 员工姓名快照
    @TableField("labor_role")
    private String laborRole; // 角色：EXECUTOR/ASSISTANT/SUPERVISOR
    @TableField("work_start_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime workStartAt; // 开始时间
    @TableField("work_end_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime workEndAt; // 结束时间
    @TableField("labor_minutes")
    private Integer laborMinutes; // 工时
    @TableField("hourly_rate")
    private BigDecimal hourlyRate; // 时薪
    @TableField("labor_cost")
    private BigDecimal laborCost; // 人工成本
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

    public Long getMaintenanceTaskId() {
        return maintenanceTaskId;
    }

    public void setMaintenanceTaskId(Long maintenanceTaskId) {
        this.maintenanceTaskId = maintenanceTaskId;
    }

    public Long getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(Long employeeId) {
        this.employeeId = employeeId;
    }

    public String getEmployeeNameSnapshot() {
        return employeeNameSnapshot;
    }

    public void setEmployeeNameSnapshot(String employeeNameSnapshot) {
        this.employeeNameSnapshot = employeeNameSnapshot;
    }

    public String getLaborRole() {
        return laborRole;
    }

    public void setLaborRole(String laborRole) {
        this.laborRole = laborRole;
    }

    public LocalDateTime getWorkStartAt() {
        return workStartAt;
    }

    public void setWorkStartAt(LocalDateTime workStartAt) {
        this.workStartAt = workStartAt;
    }

    public LocalDateTime getWorkEndAt() {
        return workEndAt;
    }

    public void setWorkEndAt(LocalDateTime workEndAt) {
        this.workEndAt = workEndAt;
    }

    public Integer getLaborMinutes() {
        return laborMinutes;
    }

    public void setLaborMinutes(Integer laborMinutes) {
        this.laborMinutes = laborMinutes;
    }

    public BigDecimal getHourlyRate() {
        return hourlyRate;
    }

    public void setHourlyRate(BigDecimal hourlyRate) {
        this.hourlyRate = hourlyRate;
    }

    public BigDecimal getLaborCost() {
        return laborCost;
    }

    public void setLaborCost(BigDecimal laborCost) {
        this.laborCost = laborCost;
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
