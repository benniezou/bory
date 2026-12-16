package com.bory.qms.Inspection.domain;

import java.io.Serializable;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import jakarta.validation.constraints.NotBlank;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 检验方案版本主表，对应数据库表 qm_inspection_plan
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("qm_inspection_plan")
public class InspectionPlan implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键，Snowflake ID；一个ID代表一个方案版本 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 检验方案族编码 */
    private String planCode;

    /** 检验方案名称 */
    @NotBlank(message = "检验方案编码与名称必填")
    private String planName;

    /** 版本号，从1开始递增 */
    private Integer versionNo;

    /** 检验类型：IQC/FAI/IPQC/OPQC/FQC/OQC */
    @NotBlank(message = "检验类型必填")
    private String inspectionType;

    /** 触发方式：MANUAL/AUTO/EVENT/TIMER */
    private String triggerMode;

    /** 方案说明 */
    private String description;

    /** 状态：DRAFT/PUBLISHED/OBSOLETE */
    private String status;

    /** 生效时间 */
    private Date effectiveFrom;

    /** 失效时间 */
    private Date effectiveTo;

    /** 发布人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long publishedBy;

    /** 发布时间 */
    private Date publishedAt;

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

    public String getPlanCode()
    {
        return planCode;
    }

    public void setPlanCode(String planCode)
    {
        this.planCode = planCode;
    }

    public String getPlanName()
    {
        return planName;
    }

    public void setPlanName(String planName)
    {
        this.planName = planName;
    }

    public Integer getVersionNo()
    {
        return versionNo;
    }

    public void setVersionNo(Integer versionNo)
    {
        this.versionNo = versionNo;
    }

    public String getInspectionType()
    {
        return inspectionType;
    }

    public void setInspectionType(String inspectionType)
    {
        this.inspectionType = inspectionType;
    }

    public String getTriggerMode()
    {
        return triggerMode;
    }

    public void setTriggerMode(String triggerMode)
    {
        this.triggerMode = triggerMode;
    }

    public String getDescription()
    {
        return description;
    }

    public void setDescription(String description)
    {
        this.description = description;
    }

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    public Date getEffectiveFrom()
    {
        return effectiveFrom;
    }

    public void setEffectiveFrom(Date effectiveFrom)
    {
        this.effectiveFrom = effectiveFrom;
    }

    public Date getEffectiveTo()
    {
        return effectiveTo;
    }

    public void setEffectiveTo(Date effectiveTo)
    {
        this.effectiveTo = effectiveTo;
    }

    public Long getPublishedBy()
    {
        return publishedBy;
    }

    public void setPublishedBy(Long publishedBy)
    {
        this.publishedBy = publishedBy;
    }

    public Date getPublishedAt()
    {
        return publishedAt;
    }

    public void setPublishedAt(Date publishedAt)
    {
        this.publishedAt = publishedAt;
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
