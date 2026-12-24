package com.bory.gad.purchase.dto;

import java.math.BigDecimal;

/** 调拨明细输入。 */
public class StockTransferLineInput {

    private Long itemId;

    private String lotNo;

    private BigDecimal transferQty;

    private String remark;

    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }
    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }
    public BigDecimal getTransferQty() { return transferQty; }
    public void setTransferQty(BigDecimal transferQty) { this.transferQty = transferQty; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
