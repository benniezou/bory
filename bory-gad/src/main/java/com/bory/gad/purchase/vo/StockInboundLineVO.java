package com.bory.gad.purchase.vo;

/** 入库明细出参（GAD-02.1.7 §5.2）。 */
public class StockInboundLineVO {

    private String id;

    private String inboundId;

    private Integer lineNo;

    private String receiptLineId;

    private String requestLineId;

    private String itemId;

    /** 物品快照取自来源验收明细（入库明细表本身不落名称快照） */
    private String itemCode;

    private String itemName;

    private String unitCode;

    private String stockUnitCode;

    private String conversionFactor;

    private String locationId;

    private String lotNo;

    private String inboundQty;

    private String unitCost;

    private String amount;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getInboundId() { return inboundId; }
    public void setInboundId(String inboundId) { this.inboundId = inboundId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public String getReceiptLineId() { return receiptLineId; }
    public void setReceiptLineId(String receiptLineId) { this.receiptLineId = receiptLineId; }
    public String getRequestLineId() { return requestLineId; }
    public void setRequestLineId(String requestLineId) { this.requestLineId = requestLineId; }
    public String getItemId() { return itemId; }
    public void setItemId(String itemId) { this.itemId = itemId; }
    public String getItemCode() { return itemCode; }
    public void setItemCode(String itemCode) { this.itemCode = itemCode; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public String getStockUnitCode() { return stockUnitCode; }
    public void setStockUnitCode(String stockUnitCode) { this.stockUnitCode = stockUnitCode; }
    public String getConversionFactor() { return conversionFactor; }
    public void setConversionFactor(String conversionFactor) { this.conversionFactor = conversionFactor; }
    public String getLocationId() { return locationId; }
    public void setLocationId(String locationId) { this.locationId = locationId; }
    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }
    public String getInboundQty() { return inboundQty; }
    public void setInboundQty(String inboundQty) { this.inboundQty = inboundQty; }
    public String getUnitCost() { return unitCost; }
    public void setUnitCost(String unitCost) { this.unitCost = unitCost; }
    public String getAmount() { return amount; }
    public void setAmount(String amount) { this.amount = amount; }
}
