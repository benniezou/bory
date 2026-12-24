package com.bory.gad.purchase.dto;

import java.math.BigDecimal;

/** 盘点实盘录入明细。 */
public class StockCountEntryItem {

    private Long lineId;

    private BigDecimal countedQty;

    private String differenceReason;

    public Long getLineId() { return lineId; }
    public void setLineId(Long lineId) { this.lineId = lineId; }
    public BigDecimal getCountedQty() { return countedQty; }
    public void setCountedQty(BigDecimal countedQty) { this.countedQty = countedQty; }
    public String getDifferenceReason() { return differenceReason; }
    public void setDifferenceReason(String differenceReason) { this.differenceReason = differenceReason; }
}
