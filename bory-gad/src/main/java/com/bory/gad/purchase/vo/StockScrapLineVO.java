package com.bory.gad.purchase.vo;

/** 报废明细视图。 */
public class StockScrapLineVO {

    private String id;

    private String scrapId;

    private Integer lineNo;

    private String itemId;

    private String itemCode;

    private String itemName;

    private String locationId;

    private String lotNo;

    private String unitCode;

    private String scrapQty;

    private String unitCost;

    private String scrapAmount;

    private String reasonDetail;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getScrapId() { return scrapId; }
    public void setScrapId(String scrapId) { this.scrapId = scrapId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public String getItemId() { return itemId; }
    public void setItemId(String itemId) { this.itemId = itemId; }
    public String getItemCode() { return itemCode; }
    public void setItemCode(String itemCode) { this.itemCode = itemCode; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public String getLocationId() { return locationId; }
    public void setLocationId(String locationId) { this.locationId = locationId; }
    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public String getScrapQty() { return scrapQty; }
    public void setScrapQty(String scrapQty) { this.scrapQty = scrapQty; }
    public String getUnitCost() { return unitCost; }
    public void setUnitCost(String unitCost) { this.unitCost = unitCost; }
    public String getScrapAmount() { return scrapAmount; }
    public void setScrapAmount(String scrapAmount) { this.scrapAmount = scrapAmount; }
    public String getReasonDetail() { return reasonDetail; }
    public void setReasonDetail(String reasonDetail) { this.reasonDetail = reasonDetail; }
}
