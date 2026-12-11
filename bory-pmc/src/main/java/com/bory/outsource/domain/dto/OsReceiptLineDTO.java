package com.bory.outsource.domain.dto;

import java.math.BigDecimal;

/**
 * 委外收货单明细行入参：只声明关联与数量，物料快照由订单行带出。
 * <p>PROCESS 委外行可指定工序行；库位必填（入库过账需要目标库区与库位）。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class OsReceiptLineDTO
{
    /** 行号：空按顺序生成 */
    private Integer lineNo;

    /** 委外订单明细ID */
    private Long orderDetailId;

    /** 委外工序行ID：工序委外时填写，必须属于该订单明细 */
    private Long orderOperationId;

    /** 收货库位 site.id（usage=BIN） */
    private Long locationSiteId;

    /** 批次号：空表示无批次 */
    private String lotNo;

    /** 本次报检量 */
    private BigDecimal qty;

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

    public Long getLocationSiteId()
    {
        return locationSiteId;
    }

    public void setLocationSiteId(Long locationSiteId)
    {
        this.locationSiteId = locationSiteId;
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
}
