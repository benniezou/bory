package com.bory.qms.capa.domain;

import java.io.Serializable;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 纠正和预防措施CAPA主表，对应数据库表 qm_capa
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("qm_capa")
public class Capa implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键，Snowflake ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** CAPA编号 */
    private String capaNo;

    /** 类型：CORRECTIVE/PREVENTIVE/BOTH */
    private String capaType;

    /** 来源：NCR/SUPPLIER/PROCESS/CUSTOMER/AUDIT/MANUAL */
    private String sourceType;

    /** 来源业务ID，例如NCR ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceId;

    /** 关联不合格单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ncrId;

    /** 问题标题 */
    private String title;

    /** 问题描述 */
    private String problemDescription;

    /** 原因分析方法：5WHY/FISHBONE/OTHER */
    private String rootCauseMethod;

    /** 根本原因分析 */
    private String rootCauseDescription;

    /** 责任部门ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long responsibleDeptId;

    /** 改善负责人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerId;

    /** 优先级：LOW/NORMAL/HIGH/URGENT */
    private String priority;

    /** 状态：OPEN/ANALYZING/ACTION/VERIFYING/CLOSED/CANCELLED */
    private String capaStatus;

    /** 要求完成日期 */
    private Date targetDate;

    /** 关闭时间 */
    private Date closedAt;

    /** 关闭人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long closedBy;

    /** 创建人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long createdBy;

    /** 创建时间 */
    private Date createdAt;

    /** 更新人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long updatedBy;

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

    public String getCapaNo()
    {
        return capaNo;
    }

    public void setCapaNo(String capaNo)
    {
        this.capaNo = capaNo;
    }

    public String getCapaType()
    {
        return capaType;
    }

    public void setCapaType(String capaType)
    {
        this.capaType = capaType;
    }

    public String getSourceType()
    {
        return sourceType;
    }

    public void setSourceType(String sourceType)
    {
        this.sourceType = sourceType;
    }

    public Long getSourceId()
    {
        return sourceId;
    }

    public void setSourceId(Long sourceId)
    {
        this.sourceId = sourceId;
    }

    public Long getNcrId()
    {
        return ncrId;
    }

    public void setNcrId(Long ncrId)
    {
        this.ncrId = ncrId;
    }

    public String getTitle()
    {
        return title;
    }

    public void setTitle(String title)
    {
        this.title = title;
    }

    public String getProblemDescription()
    {
        return problemDescription;
    }

    public void setProblemDescription(String problemDescription)
    {
        this.problemDescription = problemDescription;
    }

    public String getRootCauseMethod()
    {
        return rootCauseMethod;
    }

    public void setRootCauseMethod(String rootCauseMethod)
    {
        this.rootCauseMethod = rootCauseMethod;
    }

    public String getRootCauseDescription()
    {
        return rootCauseDescription;
    }

    public void setRootCauseDescription(String rootCauseDescription)
    {
        this.rootCauseDescription = rootCauseDescription;
    }

    public Long getResponsibleDeptId()
    {
        return responsibleDeptId;
    }

    public void setResponsibleDeptId(Long responsibleDeptId)
    {
        this.responsibleDeptId = responsibleDeptId;
    }

    public Long getOwnerId()
    {
        return ownerId;
    }

    public void setOwnerId(Long ownerId)
    {
        this.ownerId = ownerId;
    }

    public String getPriority()
    {
        return priority;
    }

    public void setPriority(String priority)
    {
        this.priority = priority;
    }

    public String getCapaStatus()
    {
        return capaStatus;
    }

    public void setCapaStatus(String capaStatus)
    {
        this.capaStatus = capaStatus;
    }

    public Date getTargetDate()
    {
        return targetDate;
    }

    public void setTargetDate(Date targetDate)
    {
        this.targetDate = targetDate;
    }

    public Date getClosedAt()
    {
        return closedAt;
    }

    public void setClosedAt(Date closedAt)
    {
        this.closedAt = closedAt;
    }

    public Long getClosedBy()
    {
        return closedBy;
    }

    public void setClosedBy(Long closedBy)
    {
        this.closedBy = closedBy;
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

    public Long getUpdatedBy()
    {
        return updatedBy;
    }

    public void setUpdatedBy(Long updatedBy)
    {
        this.updatedBy = updatedBy;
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
