package com.bory.outsource.domain;

import java.math.BigDecimal;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 外协仓库存事务流水表，对应数据库表 inv_outside_transaction。
 * <p>
 * 外协仓流水：idempotent_key 唯一，重复过账被 INSERT IGNORE 吞掉。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@TableName("inv_outside_transaction")
public class InvOutsideTransaction extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String idempotentKey;

    /** ISSUE_IN/BACKFLUSH_OUT/RETURN_OUT/REPLENISH_IN/ADJUST_IN/ADJUST_OUT */
    private String txnType;

    /** IN/OUT */
    private String direction;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long warehouseSiteId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long supplierId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    private String materialCode;

    private String materialName;

    private String lotNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long locationSiteId;

    private BigDecimal qty;

    private BigDecimal unitCost;

    private BigDecimal beforeQty;

    private BigDecimal afterQty;

    private String bizType;

    private String bizNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long docId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long docLineId;

    private String operator;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date txnTime;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getIdempotentKey()
    {
        return idempotentKey;
    }

    public void setIdempotentKey(String idempotentKey)
    {
        this.idempotentKey = idempotentKey;
    }

    public String getTxnType()
    {
        return txnType;
    }

    public void setTxnType(String txnType)
    {
        this.txnType = txnType;
    }

    public String getDirection()
    {
        return direction;
    }

    public void setDirection(String direction)
    {
        this.direction = direction;
    }

    public Long getWarehouseSiteId()
    {
        return warehouseSiteId;
    }

    public void setWarehouseSiteId(Long warehouseSiteId)
    {
        this.warehouseSiteId = warehouseSiteId;
    }

    public Long getSupplierId()
    {
        return supplierId;
    }

    public void setSupplierId(Long supplierId)
    {
        this.supplierId = supplierId;
    }

    public Long getMaterialId()
    {
        return materialId;
    }

    public void setMaterialId(Long materialId)
    {
        this.materialId = materialId;
    }

    public String getMaterialCode()
    {
        return materialCode;
    }

    public void setMaterialCode(String materialCode)
    {
        this.materialCode = materialCode;
    }

    public String getMaterialName()
    {
        return materialName;
    }

    public void setMaterialName(String materialName)
    {
        this.materialName = materialName;
    }

    public String getLotNo()
    {
        return lotNo;
    }

    public void setLotNo(String lotNo)
    {
        this.lotNo = lotNo;
    }

    public Long getLocationSiteId()
    {
        return locationSiteId;
    }

    public void setLocationSiteId(Long locationSiteId)
    {
        this.locationSiteId = locationSiteId;
    }

    public BigDecimal getQty()
    {
        return qty;
    }

    public void setQty(BigDecimal qty)
    {
        this.qty = qty;
    }

    public BigDecimal getUnitCost()
    {
        return unitCost;
    }

    public void setUnitCost(BigDecimal unitCost)
    {
        this.unitCost = unitCost;
    }

    public BigDecimal getBeforeQty()
    {
        return beforeQty;
    }

    public void setBeforeQty(BigDecimal beforeQty)
    {
        this.beforeQty = beforeQty;
    }

    public BigDecimal getAfterQty()
    {
        return afterQty;
    }

    public void setAfterQty(BigDecimal afterQty)
    {
        this.afterQty = afterQty;
    }

    public String getBizType()
    {
        return bizType;
    }

    public void setBizType(String bizType)
    {
        this.bizType = bizType;
    }

    public String getBizNo()
    {
        return bizNo;
    }

    public void setBizNo(String bizNo)
    {
        this.bizNo = bizNo;
    }

    public Long getDocId()
    {
        return docId;
    }

    public void setDocId(Long docId)
    {
        this.docId = docId;
    }

    public Long getDocLineId()
    {
        return docLineId;
    }

    public void setDocLineId(Long docLineId)
    {
        this.docLineId = docLineId;
    }

    public String getOperator()
    {
        return operator;
    }

    public void setOperator(String operator)
    {
        this.operator = operator;
    }

    public Date getTxnTime()
    {
        return txnTime;
    }

    public void setTxnTime(Date txnTime)
    {
        this.txnTime = txnTime;
    }
}
