package com.bory.qms.trace.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 质量跨业务批次追溯关系，对应数据库表 qm_quality_trace_link
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("qm_quality_trace_link")
public class QualityTraceLink implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键，Snowflake ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 关系类型：SOURCE/CONSUME/PRODUCE/SHIP/RETURN/REWORK/RELATED */
    private String linkType;

    /** 起点业务类型 */
    private String fromBusinessType;

    /** 起点业务ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long fromBusinessId;

    /** 终点业务类型 */
    private String toBusinessType;

    /** 终点业务ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long toBusinessId;

    /** 物料/产品ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 批次号 */
    private String batchNo;

    /** 关联数量 */
    private BigDecimal relationQty;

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

    public String getLinkType()
    {
        return linkType;
    }

    public void setLinkType(String linkType)
    {
        this.linkType = linkType;
    }

    public String getFromBusinessType()
    {
        return fromBusinessType;
    }

    public void setFromBusinessType(String fromBusinessType)
    {
        this.fromBusinessType = fromBusinessType;
    }

    public Long getFromBusinessId()
    {
        return fromBusinessId;
    }

    public void setFromBusinessId(Long fromBusinessId)
    {
        this.fromBusinessId = fromBusinessId;
    }

    public String getToBusinessType()
    {
        return toBusinessType;
    }

    public void setToBusinessType(String toBusinessType)
    {
        this.toBusinessType = toBusinessType;
    }

    public Long getToBusinessId()
    {
        return toBusinessId;
    }

    public void setToBusinessId(Long toBusinessId)
    {
        this.toBusinessId = toBusinessId;
    }

    public Long getMaterialId()
    {
        return materialId;
    }

    public void setMaterialId(Long materialId)
    {
        this.materialId = materialId;
    }

    public String getBatchNo()
    {
        return batchNo;
    }

    public void setBatchNo(String batchNo)
    {
        this.batchNo = batchNo;
    }

    public BigDecimal getRelationQty()
    {
        return relationQty;
    }

    public void setRelationQty(BigDecimal relationQty)
    {
        this.relationQty = relationQty;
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
