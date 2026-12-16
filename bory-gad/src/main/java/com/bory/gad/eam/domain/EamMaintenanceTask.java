package com.bory.gad.eam.domain;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.springframework.format.annotation.DateTimeFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 设备保养任务（状态机 SCHEDULED → EXECUTING → COMPLETED）。
 *
 * @author bory
 * @date 2026-12-05
 */
@TableName("md_equipment_maintenance_task")
public class EamMaintenanceTask extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("factory_id")
    private Long factoryId;

    @TableField("plant_code")
    private String plantCode;

    /** 任务号（编码引擎 EAM_MAINTENANCE：PM+yyyyMM+5位流水） */
    @TableField("task_no")
    private String taskNo;

    @TableField("equip_id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long equipId;

    /** 设备编码快照 */
    @TableField("equip_code")
    private String equipCode;

    /** 设备名称快照 */
    @TableField("equip_name")
    private String equipName;

    /** 保养级别（LEVEL_1/LEVEL_2/OVERHAUL） */
    @TableField("level")
    private String level;

    @TableField("plan_date")
    private LocalDate planDate;

    /** 实际完工时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("actual_finish_time")
    private LocalDateTime actualFinishTime;

    @TableField("executor")
    private String executor;

    /** 状态（SCHEDULED/EXECUTING/COMPLETED） */
    @TableField("status")
    private String status;

    @TableField("work_hours")
    private BigDecimal workHours;

    /** 作业标准与项目清单 */
    @TableField("checklist_summary")
    private String checklistSummary;

    @TableField(value = "update_by_name", fill = FieldFill.INSERT_UPDATE)
    private String updateByName;

    @TableLogic(value = "0", delval = "1")
    @TableField("is_deleted")
    private Integer isDeleted;

    @Version
    @TableField("version")
    private Integer version;

    /** 是否逾期（查询/工作台实时计算，不落库） */
    @TableField(exist = false)
    private Boolean overdue;

    /** 计划日期起（查询条件，不落库） */
    @TableField(exist = false)
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate beginPlanDate;

    /** 计划日期止（查询条件，不落库） */
    @TableField(exist = false)
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endPlanDate;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

    public Long getFactoryId() { return factoryId; }
    public void setFactoryId(Long factoryId) { this.factoryId = factoryId; }

    public String getPlantCode() { return plantCode; }
    public void setPlantCode(String plantCode) { this.plantCode = plantCode; }

    public String getTaskNo() { return taskNo; }
    public void setTaskNo(String taskNo) { this.taskNo = taskNo; }

    public Long getEquipId() { return equipId; }
    public void setEquipId(Long equipId) { this.equipId = equipId; }

    public String getEquipCode() { return equipCode; }
    public void setEquipCode(String equipCode) { this.equipCode = equipCode; }

    public String getEquipName() { return equipName; }
    public void setEquipName(String equipName) { this.equipName = equipName; }

    public String getLevel() { return level; }
    public void setLevel(String level) { this.level = level; }

    public LocalDate getPlanDate() { return planDate; }
    public void setPlanDate(LocalDate planDate) { this.planDate = planDate; }

    public LocalDateTime getActualFinishTime() { return actualFinishTime; }
    public void setActualFinishTime(LocalDateTime actualFinishTime) { this.actualFinishTime = actualFinishTime; }

    public String getExecutor() { return executor; }
    public void setExecutor(String executor) { this.executor = executor; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public BigDecimal getWorkHours() { return workHours; }
    public void setWorkHours(BigDecimal workHours) { this.workHours = workHours; }

    public String getChecklistSummary() { return checklistSummary; }
    public void setChecklistSummary(String checklistSummary) { this.checklistSummary = checklistSummary; }

    public String getUpdateByName() { return updateByName; }
    public void setUpdateByName(String updateByName) { this.updateByName = updateByName; }

    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }

    public Boolean getOverdue() { return overdue; }
    public void setOverdue(Boolean overdue) { this.overdue = overdue; }

    public LocalDate getBeginPlanDate() { return beginPlanDate; }
    public void setBeginPlanDate(LocalDate beginPlanDate) { this.beginPlanDate = beginPlanDate; }

    public LocalDate getEndPlanDate() { return endPlanDate; }
    public void setEndPlanDate(LocalDate endPlanDate) { this.endPlanDate = endPlanDate; }
}
