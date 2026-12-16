package com.bory.qms.inspection.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 检验发现的缺陷明细，对应数据库表 qm_inspection_defect
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("qm_inspection_defect")
public class InspectionDefect implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键，Snowflake ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 检验执行单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long inspectionOrderId;

    /** 检验任务项目ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long taskItemId;

    /** 对应测量结果ID；汇总型缺陷可为空 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long inspectionResultId;

    /** 缺陷代码ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long defectCodeId;

    /** 缺陷代码快照 */
    private String defectCodeSnapshot;

    /** 缺陷名称快照 */
    private String defectNameSnapshot;

    /** 缺陷等级：CRITICAL/MAJOR/MINOR */
    private String defectLevel;

    /** 缺陷数量/发生次数 */
    private BigDecimal defectQty;

    /** 缺陷描述 */
    private String description;

    /** 记录人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long createdBy;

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

    public Long getInspectionOrderId()
    {
        return inspectionOrderId;
    }

    public void setInspectionOrderId(Long inspectionOrderId)
    {
        this.inspectionOrderId = inspectionOrderId;
    }

    public Long getTaskItemId()
    {
        return taskItemId;
    }

    public void setTaskItemId(Long taskItemId)
    {
        this.taskItemId = taskItemId;
    }

    public Long getInspectionResultId()
    {
        return inspectionResultId;
    }

    public void setInspectionResultId(Long inspectionResultId)
    {
        this.inspectionResultId = inspectionResultId;
    }

    public Long getDefectCodeId()
    {
        return defectCodeId;
    }

    public void setDefectCodeId(Long defectCodeId)
    {
        this.defectCodeId = defectCodeId;
    }

    public String getDefectCodeSnapshot()
    {
        return defectCodeSnapshot;
    }

    public void setDefectCodeSnapshot(String defectCodeSnapshot)
    {
        this.defectCodeSnapshot = defectCodeSnapshot;
    }

    public String getDefectNameSnapshot()
    {
        return defectNameSnapshot;
    }

    public void setDefectNameSnapshot(String defectNameSnapshot)
    {
        this.defectNameSnapshot = defectNameSnapshot;
    }

    public String getDefectLevel()
    {
        return defectLevel;
    }

    public void setDefectLevel(String defectLevel)
    {
        this.defectLevel = defectLevel;
    }

    public BigDecimal getDefectQty()
    {
        return defectQty;
    }

    public void setDefectQty(BigDecimal defectQty)
    {
        this.defectQty = defectQty;
    }

    public String getDescription()
    {
        return description;
    }

    public void setDescription(String description)
    {
        this.description = description;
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
}
