package com.bory.qms.domain;

import java.io.Serializable;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 定时巡检排程实例，对应数据库表 md_equipment_patrol_schedule
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("md_equipment_patrol_schedule")
public class QmPatrolSchedule implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键，Snowflake ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 幂等排程键：规则+生产对象+计划时间 */
    private String scheduleKey;

    /** 巡检规则ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long patrolRuleId;

    /** 生产工单ID，逻辑关联生产模块 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long productionOrderId;

    /** 生产工序任务ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long productionOperationId;

    /** 设备ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long equipmentId;

    /** 计划巡检时间 */
    private Date scheduledAt;

    /** 最迟完成时间 */
    private Date dueAt;

    /** 状态：PENDING/GENERATED/COMPLETED/SKIPPED/OVERDUE */
    private String scheduleStatus;

    /** 生成的检验任务ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long inspectionTaskId;

    /** 任务生成时间 */
    private Date generatedAt;

    /** 完成时间 */
    private Date completedAt;

    /** 跳过原因 */
    private String skipReason;

    /** 创建时间 */
    private Date createdAt;

    /** 更新时间 */
    private Date updatedAt;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getScheduleKey()
    {
        return scheduleKey;
    }

    public void setScheduleKey(String scheduleKey)
    {
        this.scheduleKey = scheduleKey;
    }

    public Long getPatrolRuleId()
    {
        return patrolRuleId;
    }

    public void setPatrolRuleId(Long patrolRuleId)
    {
        this.patrolRuleId = patrolRuleId;
    }

    public Long getProductionOrderId()
    {
        return productionOrderId;
    }

    public void setProductionOrderId(Long productionOrderId)
    {
        this.productionOrderId = productionOrderId;
    }

    public Long getProductionOperationId()
    {
        return productionOperationId;
    }

    public void setProductionOperationId(Long productionOperationId)
    {
        this.productionOperationId = productionOperationId;
    }

    public Long getEquipmentId()
    {
        return equipmentId;
    }

    public void setEquipmentId(Long equipmentId)
    {
        this.equipmentId = equipmentId;
    }

    public Date getScheduledAt()
    {
        return scheduledAt;
    }

    public void setScheduledAt(Date scheduledAt)
    {
        this.scheduledAt = scheduledAt;
    }

    public Date getDueAt()
    {
        return dueAt;
    }

    public void setDueAt(Date dueAt)
    {
        this.dueAt = dueAt;
    }

    public String getScheduleStatus()
    {
        return scheduleStatus;
    }

    public void setScheduleStatus(String scheduleStatus)
    {
        this.scheduleStatus = scheduleStatus;
    }

    public Long getInspectionTaskId()
    {
        return inspectionTaskId;
    }

    public void setInspectionTaskId(Long inspectionTaskId)
    {
        this.inspectionTaskId = inspectionTaskId;
    }

    public Date getGeneratedAt()
    {
        return generatedAt;
    }

    public void setGeneratedAt(Date generatedAt)
    {
        this.generatedAt = generatedAt;
    }

    public Date getCompletedAt()
    {
        return completedAt;
    }

    public void setCompletedAt(Date completedAt)
    {
        this.completedAt = completedAt;
    }

    public String getSkipReason()
    {
        return skipReason;
    }

    public void setSkipReason(String skipReason)
    {
        this.skipReason = skipReason;
    }

    public Date getCreatedAt()
    {
        return createdAt;
    }

    public void setCreatedAt(Date createdAt)
    {
        this.createdAt = createdAt;
    }

    public Date getUpdatedAt()
    {
        return updatedAt;
    }

    public void setUpdatedAt(Date updatedAt)
    {
        this.updatedAt = updatedAt;
    }
}
