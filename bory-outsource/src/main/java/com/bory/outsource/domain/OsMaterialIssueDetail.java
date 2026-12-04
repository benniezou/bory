package com.bory.outsource.domain;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 委外发料单明细表，对应数据库表 os_material_issue_detail。
 * <p>
 * 追加型明细，无逻辑删除；outside_txn_id 指向台账流水。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@TableName("os_material_issue_detail")
public class OsMaterialIssueDetail extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long issueId;

    private Integer lineNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long orderMaterialId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    private String materialCode;

    private String materialName;

    private String specModel;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long warehouseSiteId;

    private String warehouseName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long zoneSiteId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long locationSiteId;

    private String locationName;

    private String lotNo;

    private BigDecimal qty;

    private BigDecimal unitCost;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long outsideTxnId;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getIssueId()
    {
        return issueId;
    }

    public void setIssueId(Long issueId)
    {
        this.issueId = issueId;
    }

    public Integer getLineNo()
    {
        return lineNo;
    }

    public void setLineNo(Integer lineNo)
    {
        this.lineNo = lineNo;
    }

    public Long getOrderMaterialId()
    {
        return orderMaterialId;
    }

    public void setOrderMaterialId(Long orderMaterialId)
    {
        this.orderMaterialId = orderMaterialId;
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

    public Long getWarehouseSiteId()
    {
        return warehouseSiteId;
    }

    public void setWarehouseSiteId(Long warehouseSiteId)
    {
        this.warehouseSiteId = warehouseSiteId;
    }

    public String getWarehouseName()
    {
        return warehouseName;
    }

    public void setWarehouseName(String warehouseName)
    {
        this.warehouseName = warehouseName;
    }

    public Long getZoneSiteId()
    {
        return zoneSiteId;
    }

    public void setZoneSiteId(Long zoneSiteId)
    {
        this.zoneSiteId = zoneSiteId;
    }

    public Long getLocationSiteId()
    {
        return locationSiteId;
    }

    public void setLocationSiteId(Long locationSiteId)
    {
        this.locationSiteId = locationSiteId;
    }

    public String getLocationName()
    {
        return locationName;
    }

    public void setLocationName(String locationName)
    {
        this.locationName = locationName;
    }

    public String getLotNo()
    {
        return lotNo;
    }

    public void setLotNo(String lotNo)
    {
        this.lotNo = lotNo;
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

    public Long getOutsideTxnId()
    {
        return outsideTxnId;
    }

    public void setOutsideTxnId(Long outsideTxnId)
    {
        this.outsideTxnId = outsideTxnId;
    }
}
