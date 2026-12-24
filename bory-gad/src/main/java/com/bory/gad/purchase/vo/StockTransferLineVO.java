package com.bory.gad.purchase.vo;

/** 调拨明细视图。 */
public class StockTransferLineVO {

    private String id;

    private String transferId;

    private Integer lineNo;

    private String itemId;

    private String itemCode;

    private String itemName;

    private String lotNo;

    private String unitCode;

    private String transferQty;

    private String shippedQty;

    private String receivedQty;

    private String unitCost;

    private String lineStatus;

    private String remark;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTransferId() { return transferId; }
    public void setTransferId(String transferId) { this.transferId = transferId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public String getItemId() { return itemId; }
    public void setItemId(String itemId) { this.itemId = itemId; }
    public String getItemCode() { return itemCode; }
    public void setItemCode(String itemCode) { this.itemCode = itemCode; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public String getTransferQty() { return transferQty; }
    public void setTransferQty(String transferQty) { this.transferQty = transferQty; }
    public String getShippedQty() { return shippedQty; }
    public void setShippedQty(String shippedQty) { this.shippedQty = shippedQty; }
    public String getReceivedQty() { return receivedQty; }
    public void setReceivedQty(String receivedQty) { this.receivedQty = receivedQty; }
    public String getUnitCost() { return unitCost; }
    public void setUnitCost(String unitCost) { this.unitCost = unitCost; }
    public String getLineStatus() { return lineStatus; }
    public void setLineStatus(String lineStatus) { this.lineStatus = lineStatus; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
