package com.bory.gad.purchase.dto;

import java.math.BigDecimal;

/** 盘点复盘录入明细（复盘人必须不同于初盘人）。 */
public class StockCountRecountItem {

    private Long lineId;

    private BigDecimal recountQty;

    private String differenceReason;

    public Long getLineId() { return lineId; }
    public void setLineId(Long lineId) { this.lineId = lineId; }
    public BigDecimal getRecountQty() { return recountQty; }
    public void setRecountQty(BigDecimal recountQty) { this.recountQty = recountQty; }
    public String getDifferenceReason() { return differenceReason; }
    public void setDifferenceReason(String differenceReason) { this.differenceReason = differenceReason; }
}
