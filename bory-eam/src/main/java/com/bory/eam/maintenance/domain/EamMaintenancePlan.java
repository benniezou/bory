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
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 统一巡检引擎表 eam_maintenance_plan 实体（由权威 DDL 生成，字段与列一一对应）。 */
@TableName("eam_maintenance_plan")
public class EamMaintenancePlan implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id; // 雪花主键
    @TableField("plan_code")
    private String planCode; // 保养计划编号
    @TableField("plan_name")
    private String planName; // 保养计划名称
    @TableField("standard_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long standardId; // 保养标准ID，eam_maintenance_standard.id
    @TableField("maintenance_type")
    private String maintenanceType; // 保养类型：ROUTINE/PREVENTIVE/OVERHAUL
    @TableField("trigger_mode")
    private String triggerMode; // 触发方式：CALENDAR/RUN_HOURS/PRODUCTION_QTY/COMBINED/MANUAL
    @TableField("calendar_interval_value")
    private Integer calendarIntervalValue; // 日历间隔值
    @TableField("calendar_interval_unit")
    private String calendarIntervalUnit; // 日历间隔单位：DAY/WEEK/MONTH
    @TableField("run_hours_interval")
    private BigDecimal runHoursInterval; // 运行小时间隔
    @TableField("production_qty_interval")
    private BigDecimal productionQtyInterval; // 产量间隔
    @TableField("combined_policy")
    private String combinedPolicy; // 组合策略：ANY/ALL
    @TableField("lead_time_hours")
    private Integer leadTimeHours; // 提前生成小时数
    @TableField("start_date")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate startDate; // 开始日期
    @TableField("end_date")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate endDate; // 结束日期
    @TableField("default_assignee_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long defaultAssigneeId; // 默认执行人ID
    @TableField("require_shutdown")
    private Integer requireShutdown; // 是否要求停机：0否1是
    @TableField("generation_enabled")
    private Integer generationEnabled; // 是否自动生成任务：0否1是
    @TableField("status")
    private String status; // 状态：DRAFT/ACTIVE/SUSPENDED/CLOSED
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

    public String getPlanCode() {
        return planCode;
    }

    public void setPlanCode(String planCode) {
        this.planCode = planCode;
    }

    public String getPlanName() {
        return planName;
    }

    public void setPlanName(String planName) {
        this.planName = planName;
    }

    public Long getStandardId() {
        return standardId;
    }

    public void setStandardId(Long standardId) {
        this.standardId = standardId;
    }

    public String getMaintenanceType() {
        return maintenanceType;
    }

    public void setMaintenanceType(String maintenanceType) {
        this.maintenanceType = maintenanceType;
    }

    public String getTriggerMode() {
        return triggerMode;
    }

    public void setTriggerMode(String triggerMode) {
        this.triggerMode = triggerMode;
    }

    public Integer getCalendarIntervalValue() {
        return calendarIntervalValue;
    }

    public void setCalendarIntervalValue(Integer calendarIntervalValue) {
        this.calendarIntervalValue = calendarIntervalValue;
    }

    public String getCalendarIntervalUnit() {
        return calendarIntervalUnit;
    }

    public void setCalendarIntervalUnit(String calendarIntervalUnit) {
        this.calendarIntervalUnit = calendarIntervalUnit;
    }

    public BigDecimal getRunHoursInterval() {
        return runHoursInterval;
    }

    public void setRunHoursInterval(BigDecimal runHoursInterval) {
        this.runHoursInterval = runHoursInterval;
    }

    public BigDecimal getProductionQtyInterval() {
        return productionQtyInterval;
    }

    public void setProductionQtyInterval(BigDecimal productionQtyInterval) {
        this.productionQtyInterval = productionQtyInterval;
    }

    public String getCombinedPolicy() {
        return combinedPolicy;
    }

    public void setCombinedPolicy(String combinedPolicy) {
        this.combinedPolicy = combinedPolicy;
    }

    public Integer getLeadTimeHours() {
        return leadTimeHours;
    }

    public void setLeadTimeHours(Integer leadTimeHours) {
        this.leadTimeHours = leadTimeHours;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    public Long getDefaultAssigneeId() {
        return defaultAssigneeId;
    }

    public void setDefaultAssigneeId(Long defaultAssigneeId) {
        this.defaultAssigneeId = defaultAssigneeId;
    }

    public Integer getRequireShutdown() {
        return requireShutdown;
    }

    public void setRequireShutdown(Integer requireShutdown) {
        this.requireShutdown = requireShutdown;
    }

    public Integer getGenerationEnabled() {
        return generationEnabled;
    }

    public void setGenerationEnabled(Integer generationEnabled) {
        this.generationEnabled = generationEnabled;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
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
