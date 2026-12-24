package com.bory.outsource.domain.dto;

import java.math.BigDecimal;

/**
 * 外协仓扣减分段：记录一次扣减命中的批次、库位、数量、成本与对应流水 ID。
 *
 * @author bory
 * @date 2026-12-02
 */
public class OutsideStockSegment
{
    /** 本段对应的 OUT 流水 ID，供上游单据回写 outside_txn_id */
    private Long txnId;

    /** 批次号 */
    private String lotNo;

    /** 库位 ID */
    private Long locationSiteId;

    /** 本段扣减数量 */
    private BigDecimal qty;

    /** 本段单位成本 */
    private BigDecimal unitCost;

    public OutsideStockSegment() { }

    public OutsideStockSegment(Long txnId, String lotNo, Long locationSiteId, BigDecimal qty, BigDecimal unitCost)
    {
        this.txnId = txnId;
        this.lotNo = lotNo;
        this.locationSiteId = locationSiteId;
        this.qty = qty;
        this.unitCost = unitCost;
    }

    public Long getTxnId()
    {
        return txnId;
    }

    public void setTxnId(Long txnId)
    {
        this.txnId = txnId;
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
