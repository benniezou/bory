package com.bory.outsource.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.math.BigDecimal;

/**
 * 委外收货单明细表，对应数据库表 os_receipt_detail。
 * <p>
 * 追加型明细，无逻辑删除；回写订单行与发料消耗。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@TableName("os_receipt_detail")
public class OsReceiptDetail extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long receiptId;

    private Integer lineNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long orderDetailId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long orderOperationId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    private String materialCode;

    private String materialName;

    private String specModel;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long unitId;

    private String unitName;

    /** 报检量 */
    private BigDecimal qty;

    private BigDecimal qualifiedQty;

    private BigDecimal rejectedQty;

    private BigDecimal scrapQty;

    private String lotNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long locationSiteId;

    private String backflushStatus;

    private String qcRequired;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long qcRecordId;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getReceiptId()
    {
        return receiptId;
    }

    public void setReceiptId(Long receiptId)
    {
        this.receiptId = receiptId;
    }

    public Integer getLineNo()
    {
        return lineNo;
    }

    public void setLineNo(Integer lineNo)
    {
        this.lineNo = lineNo;
    }

    public Long getOrderDetailId()
    {
        return orderDetailId;
    }

    public void setOrderDetailId(Long orderDetailId)
    {
        this.orderDetailId = orderDetailId;
    }

    public Long getOrderOperationId()
    {
        return orderOperationId;
    }

    public void setOrderOperationId(Long orderOperationId)
    {
        this.orderOperationId = orderOperationId;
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

    public BigDecimal getQty()
    {
        return qty;
    }

    public void setQty(BigDecimal qty)
    {
        this.qty = qty;
    }

    public BigDecimal getQualifiedQty()
    {
        return qualifiedQty;
    }

    public void setQualifiedQty(BigDecimal qualifiedQty)
    {
        this.qualifiedQty = qualifiedQty;
    }

    public BigDecimal getRejectedQty()
    {
        return rejectedQty;
    }

    public void setRejectedQty(BigDecimal rejectedQty)
    {
        this.rejectedQty = rejectedQty;
    }

    public BigDecimal getScrapQty()
    {
        return scrapQty;
    }

    public void setScrapQty(BigDecimal scrapQty)
    {
        this.scrapQty = scrapQty;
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

    public String getBackflushStatus()
    {
        return backflushStatus;
    }

    public void setBackflushStatus(String backflushStatus)
    {
        this.backflushStatus = backflushStatus;
    }

    public String getQcRequired()
    {
        return qcRequired;
    }

    public void setQcRequired(String qcRequired)
    {
        this.qcRequired = qcRequired;
    }

    public Long getQcRecordId()
    {
        return qcRecordId;
    }

    public void setQcRecordId(Long qcRecordId)
    {
        this.qcRecordId = qcRecordId;
    }
}
