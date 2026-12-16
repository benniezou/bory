package com.bory.gad.purchase.dto;

import java.math.BigDecimal;

/** 调拨调入确认明细：支持部分调入。 */
public class StockTransferReceiveItem {

    private Long lineId;

    private BigDecimal receivedQty;

    private String remark;

    public Long getLineId() { return lineId; }
    public void setLineId(Long lineId) { this.lineId = lineId; }
    public BigDecimal getReceivedQty() { return receivedQty; }
    public void setReceivedQty(BigDecimal receivedQty) { this.receivedQty = receivedQty; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
