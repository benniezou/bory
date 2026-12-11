package com.bory.outsource.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.math.BigDecimal;

/**
 * 委外用料清单表，对应数据库表 os_order_material。
 * <p>
 * 双边供料：supply_mode=COMPANY 由本厂发料（发料单），SUPPLIER 由供应商自备。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@TableName("os_order_material")
public class OsOrderMaterial extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long orderId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long orderDetailId;

    private Integer lineNo;

    /** COMPANY/SUPPLIER */
    private String supplyMode;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    private String materialCode;

    private String materialName;

    private String specModel;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long unitId;

    private String unitName;

    private BigDecimal perQty;

    private BigDecimal lossRate;

    private BigDecimal planQty;

    private BigDecimal issuedQty;

    private BigDecimal returnedQty;

    private BigDecimal consumedQty;

    private BigDecimal scrapQty;

    private BigDecimal unitCost;

    @TableLogic
    private String delFlag;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getOrderId()
    {
        return orderId;
    }

    public void setOrderId(Long orderId)
    {
        this.orderId = orderId;
    }

    public Long getOrderDetailId()
    {
        return orderDetailId;
    }

    public void setOrderDetailId(Long orderDetailId)
    {
        this.orderDetailId = orderDetailId;
    }

    public Integer getLineNo()
    {
        return lineNo;
    }

    public void setLineNo(Integer lineNo)
    {
        this.lineNo = lineNo;
    }

    public String getSupplyMode()
    {
        return supplyMode;
    }

    public void setSupplyMode(String supplyMode)
    {
        this.supplyMode = supplyMode;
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

    public BigDecimal getPerQty()
    {
        return perQty;
    }

    public void setPerQty(BigDecimal perQty)
    {
        this.perQty = perQty;
    }

    public BigDecimal getLossRate()
    {
        return lossRate;
    }

    public void setLossRate(BigDecimal lossRate)
    {
        this.lossRate = lossRate;
    }

    public BigDecimal getPlanQty()
    {
        return planQty;
    }

    public void setPlanQty(BigDecimal planQty)
    {
        this.planQty = planQty;
    }

    public BigDecimal getIssuedQty()
    {
        return issuedQty;
    }

    public void setIssuedQty(BigDecimal issuedQty)
    {
        this.issuedQty = issuedQty;
    }

    public BigDecimal getReturnedQty()
    {
        return returnedQty;
    }

    public void setReturnedQty(BigDecimal returnedQty)
    {
        this.returnedQty = returnedQty;
    }

    public BigDecimal getConsumedQty()
    {
        return consumedQty;
    }

    public void setConsumedQty(BigDecimal consumedQty)
    {
        this.consumedQty = consumedQty;
    }

    public BigDecimal getScrapQty()
    {
        return scrapQty;
    }

    public void setScrapQty(BigDecimal scrapQty)
    {
        this.scrapQty = scrapQty;
    }

    public BigDecimal getUnitCost()
    {
        return unitCost;
    }

    public void setUnitCost(BigDecimal unitCost)
    {
        this.unitCost = unitCost;
    }

    public String getDelFlag()
    {
        return delFlag;
    }

    public void setDelFlag(String delFlag)
    {
        this.delFlag = delFlag;
    }
}
