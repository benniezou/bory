package com.bory.qms.masterdata.domain;

import java.io.Serializable;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import jakarta.validation.constraints.NotBlank;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 质量缺陷代码，对应数据库表 qm_defect_code
 *
 * @author bory
 * @date 2026-12-09
 */
@TableName("qm_defect_code")
public class DefectCode implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键，Snowflake ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 缺陷代码 */
    @NotBlank(message = "缺陷代码与名称必填")
    private String defectCode;

    /** 缺陷名称 */
    @NotBlank(message = "缺陷代码与名称必填")
    private String defectName;

    /** 缺陷类别 */
    private String defectCategory;

    /** 缺陷等级：CRITICAL/MAJOR/MINOR */
    private String defectLevel;

    /** 缺陷说明 */
    private String description;

    /** 是否启用：1是0否 */
    private Integer enabled;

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

    public String getDefectCode()
    {
        return defectCode;
    }

    public void setDefectCode(String defectCode)
    {
        this.defectCode = defectCode;
    }

    public String getDefectName()
    {
        return defectName;
    }

    public void setDefectName(String defectName)
    {
        this.defectName = defectName;
    }

    public String getDefectCategory()
    {
        return defectCategory;
    }

    public void setDefectCategory(String defectCategory)
    {
        this.defectCategory = defectCategory;
    }

    public String getDefectLevel()
    {
        return defectLevel;
    }

    public void setDefectLevel(String defectLevel)
    {
        this.defectLevel = defectLevel;
    }

    public String getDescription()
    {
        return description;
    }

    public void setDescription(String description)
    {
        this.description = description;
    }

    public Integer getEnabled()
    {
        return enabled;
    }

    public void setEnabled(Integer enabled)
    {
        this.enabled = enabled;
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
