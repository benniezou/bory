package com.bory.fms.gl.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import com.bory.fms.base.domain.FinanceBaseEntity;
@TableName("fm_gl_subject_aux_rule")
public class GlSubjectAuxRule extends FinanceBaseEntity
{
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("subject_id")
    private Long subjectId;

    @TableField("auxiliary_type_id")
    private Long auxiliaryTypeId;

    @TableField("required_flag")
    private Integer requiredFlag;

    @TableField(exist = false)
    private String typeCode;

    @TableField(exist = false)
    private String typeName;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getSubjectId()
    {
        return subjectId;
    }

    public void setSubjectId(Long subjectId)
    {
        this.subjectId = subjectId;
    }

    public Long getAuxiliaryTypeId()
    {
        return auxiliaryTypeId;
    }

    public void setAuxiliaryTypeId(Long auxiliaryTypeId)
    {
        this.auxiliaryTypeId = auxiliaryTypeId;
    }

    public Integer getRequiredFlag()
    {
        return requiredFlag;
    }

    public void setRequiredFlag(Integer requiredFlag)
    {
        this.requiredFlag = requiredFlag;
    }

    public String getTypeCode()
    {
        return typeCode;
    }

    public void setTypeCode(String typeCode)
    {
        this.typeCode = typeCode;
    }

    public String getTypeName()
    {
        return typeName;
    }

    public void setTypeName(String typeName)
    {
        this.typeName = typeName;
    }
}
