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
 * 外协仓批次库存余额表，对应数据库表 inv_outside_stock。
 * <p>
 * 外协仓余额：按（仓库/供应商/物料/批次/库位）唯一，并发由 SELECT ... FOR UPDATE 保证，version 仅作业务版本记录。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@TableName("inv_outside_stock")
public class InvOutsideStock extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long warehouseSiteId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long supplierId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    private String materialCode;

    private String materialName;

    private String specModel;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long unitId;

    private String unitName;

    private String lotNo;

    /** 库位ID（site.id；0=不限库位） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long locationSiteId;

    private BigDecimal qty;

    private BigDecimal unitCost;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date inboundTime;

    private String lastTxnNo;

    private Integer version;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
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

    public String getSpecModel()
    {
        return specModel;
    }

    public void setSpecModel(String specModel)
    {
        this.specModel = specModel;
    }

    public Long getUnitId()
    {
        return unitId;
    }

    public void setUnitId(Long unitId)
    {
        this.unitId = unitId;
    }

    public String getUnitName()
    {
        return unitName;
    }

    public void setUnitName(String unitName)
    {
        this.unitName = unitName;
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

    public Date getInboundTime()
    {
        return inboundTime;
    }

    public void setInboundTime(Date inboundTime)
    {
        this.inboundTime = inboundTime;
    }

    public String getLastTxnNo()
    {
        return lastTxnNo;
    }

    public void setLastTxnNo(String lastTxnNo)
    {
        this.lastTxnNo = lastTxnNo;
    }

    public Integer getVersion()
    {
        return version;
    }

    public void setVersion(Integer version)
    {
        this.version = version;
    }
}
