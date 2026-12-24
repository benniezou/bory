package com.bory.outsource.domain.dto;

import java.math.BigDecimal;

/**
 * 外协仓台账命令：入仓与扣减共用，字段按业务需要填写。
 * <p>txnType 取值以 DDL/字典为准：ISSUE_IN / REPLENISH_IN / BACKFLUSH_OUT / RETURN_OUT /
 * ADJUST_IN / ADJUST_OUT；bizType 取值：ISSUE / RECEIPT / RETURN / QC。lotNo 为空时归一为空串，
 * locationSiteId 为空时归一为 0（不限库位）。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class OutsideStockCommand
{
    /** 台账事务类型 */
    private String txnType;

    /** 来源单据类型 */
    private String bizType;

    /** 来源单据号 */
    private String bizNo;

    /** 来源单据主键 */
    private Long docId;

    /** 来源单据行主键 */
    private Long docLineId;

    /** 操作人 */
    private String operator;

    /** 外协仓（仓库库位）ID */
    private Long warehouseSiteId;

    /** 供应商 ID */
    private Long supplierId;

    /** 物料 ID */
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 规格型号快照 */
    private String specModel;

    /** 单位 ID 快照 */
    private Long unitId;

    /** 单位名称快照 */
    private String unitName;

    /** 批次号，空表示无批次 */
    private String lotNo;

    /** 库位 ID，0 表示不限库位 */
    private Long locationSiteId;

    /** 数量，必须大于 0 */
    private BigDecimal qty;

    /** 单位成本：入仓时为空按 0 计；扣减时以台账余额成本为准 */
    private BigDecimal unitCost;

    public String getTxnType()
    {
        return txnType;
    }

    public void setTxnType(String txnType)
    {
        this.txnType = txnType;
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
}
