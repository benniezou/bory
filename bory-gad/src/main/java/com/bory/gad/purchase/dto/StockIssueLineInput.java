package com.bory.gad.purchase.dto;

import java.math.BigDecimal;

/** 领用明细录入：物品快照与单位由服务端从物品档案带出，不接受前端传值。 */
public class StockIssueLineInput {

    private Long itemId;

    private Long locationId;

    private String lotNo;

    private BigDecimal requestedQty;

    private String remark;

    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }
    public BigDecimal getRequestedQty() { return requestedQty; }
    public void setRequestedQty(BigDecimal requestedQty) { this.requestedQty = requestedQty; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
