package com.bory.fms.gl.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import com.bory.fms.base.domain.FinanceBaseEntity;
@TableName("fm_gl_voucher_line_aux")
public class GlVoucherLineAux extends FinanceBaseEntity
{
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("voucher_line_id")
    private Long voucherLineId;

    @TableField("auxiliary_type_id")
    private Long auxiliaryTypeId;

    @TableField("auxiliary_item_id")
    private Long auxiliaryItemId;

    @TableField("auxiliary_code_snapshot")
    private String auxiliaryCodeSnapshot;

    @TableField("auxiliary_name_snapshot")
    private String auxiliaryNameSnapshot;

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

    public Long getVoucherLineId()
    {
        return voucherLineId;
    }

    public void setVoucherLineId(Long voucherLineId)
    {
        this.voucherLineId = voucherLineId;
    }

    public Long getAuxiliaryTypeId()
    {
        return auxiliaryTypeId;
    }

    public void setAuxiliaryTypeId(Long auxiliaryTypeId)
    {
        this.auxiliaryTypeId = auxiliaryTypeId;
    }

    public Long getAuxiliaryItemId()
    {
        return auxiliaryItemId;
    }

    public void setAuxiliaryItemId(Long auxiliaryItemId)
    {
        this.auxiliaryItemId = auxiliaryItemId;
    }

    public String getAuxiliaryCodeSnapshot()
    {
        return auxiliaryCodeSnapshot;
    }

    public void setAuxiliaryCodeSnapshot(String auxiliaryCodeSnapshot)
    {
        this.auxiliaryCodeSnapshot = auxiliaryCodeSnapshot;
    }

    public String getAuxiliaryNameSnapshot()
    {
        return auxiliaryNameSnapshot;
    }

    public void setAuxiliaryNameSnapshot(String auxiliaryNameSnapshot)
    {
        this.auxiliaryNameSnapshot = auxiliaryNameSnapshot;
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
