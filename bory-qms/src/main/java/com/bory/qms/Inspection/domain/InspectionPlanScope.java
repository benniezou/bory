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
 * 检验方案适用范围，对应数据库表 qm_inspection_plan_scope
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("qm_inspection_plan_scope")
public class InspectionPlanScope implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键，Snowflake ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 检验方案版本ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long planId;

    /** 适用对象：MATERIAL/PRODUCT/PROCESS/SUPPLIER/CUSTOMER/EQUIPMENT */
    @NotBlank(message = "适用范围类型必填")
    private String scopeType;

    /** 适用对象ID；0表示该类型全部对象 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long scopeRefId;

    /** 匹配优先级，数字越小优先级越高 */
    private Integer priorityNo;

    /** 创建时间 */
    private Date createdAt;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getPlanId()
    {
        return planId;
    }

    public void setPlanId(Long planId)
    {
        this.planId = planId;
    }

    public String getScopeType()
    {
        return scopeType;
    }

    public void setScopeType(String scopeType)
    {
        this.scopeType = scopeType;
    }

    public Long getScopeRefId()
    {
        return scopeRefId;
    }

    public void setScopeRefId(Long scopeRefId)
    {
        this.scopeRefId = scopeRefId;
    }

    public Integer getPriorityNo()
    {
        return priorityNo;
    }

    public void setPriorityNo(Integer priorityNo)
    {
        this.priorityNo = priorityNo;
    }

    public Date getCreatedAt()
    {
        return createdAt;
    }

    public void setCreatedAt(Date createdAt)
    {
        this.createdAt = createdAt;
    }
}
