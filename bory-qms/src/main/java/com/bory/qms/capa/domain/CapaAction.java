package com.bory.qms.capa.domain;

import java.io.Serializable;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * CAPA纠正预防措施明细，对应数据库表 qm_capa_action
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("qm_capa_action")
public class CapaAction implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键，Snowflake ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** CAPA主表ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long capaId;

    /** 措施类型：CONTAINMENT/CORRECTIVE/PREVENTIVE */
    private String actionType;

    /** 措施内容 */
    private String actionDescription;

    /** 措施负责人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerId;

    /** 计划完成日期 */
    private Date plannedDate;

    /** 实际完成时间 */
    private Date actualCompletedAt;

    /** 状态：PENDING/IN_PROGRESS/COMPLETED/OVERDUE/CANCELLED */
    private String actionStatus;

    /** 完成证据说明 */
    private String completionEvidence;

    /** 创建人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long createdBy;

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

    public Long getCapaId()
    {
        return capaId;
    }

    public void setCapaId(Long capaId)
    {
        this.capaId = capaId;
    }

    public String getActionType()
    {
        return actionType;
    }

    public void setActionType(String actionType)
    {
        this.actionType = actionType;
    }

    public String getActionDescription()
    {
        return actionDescription;
    }

    public void setActionDescription(String actionDescription)
    {
        this.actionDescription = actionDescription;
    }

    public Long getOwnerId()
    {
        return ownerId;
    }

    public void setOwnerId(Long ownerId)
    {
        this.ownerId = ownerId;
    }

    public Date getPlannedDate()
    {
        return plannedDate;
    }

    public void setPlannedDate(Date plannedDate)
    {
        this.plannedDate = plannedDate;
    }

    public Date getActualCompletedAt()
    {
        return actualCompletedAt;
    }

    public void setActualCompletedAt(Date actualCompletedAt)
    {
        this.actualCompletedAt = actualCompletedAt;
    }

    public String getActionStatus()
    {
        return actionStatus;
    }

    public void setActionStatus(String actionStatus)
    {
        this.actionStatus = actionStatus;
    }

    public String getCompletionEvidence()
    {
        return completionEvidence;
    }

    public void setCompletionEvidence(String completionEvidence)
    {
        this.completionEvidence = completionEvidence;
    }

    public Long getCreatedBy()
    {
        return createdBy;
    }

    public void setCreatedBy(Long createdBy)
    {
        this.createdBy = createdBy;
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
