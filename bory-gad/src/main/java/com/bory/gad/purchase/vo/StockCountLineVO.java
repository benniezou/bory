package com.bory.gad.purchase.vo;

/** 盘点明细视图；盲盘阶段 bookQty/differenceQty 由服务端置空。 */
public class StockCountLineVO {

    private String id;

    private String countId;

    private Integer lineNo;

    private String itemId;

    private String itemCode;

    private String itemName;

    private String locationId;

    private String lotNo;

    private String unitCode;

    private String bookQty;

    private String countedQty;

    private String differenceQty;

    private String differenceReason;

    private String counterId;

    private String countedAt;

    private String recountQty;

    private String recounterId;

    private String recountedAt;

    private String lineStatus;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCountId() { return countId; }
    public void setCountId(String countId) { this.countId = countId; }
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
    public String getBookQty() { return bookQty; }
    public void setBookQty(String bookQty) { this.bookQty = bookQty; }
    public String getCountedQty() { return countedQty; }
    public void setCountedQty(String countedQty) { this.countedQty = countedQty; }
    public String getDifferenceQty() { return differenceQty; }
    public void setDifferenceQty(String differenceQty) { this.differenceQty = differenceQty; }
    public String getDifferenceReason() { return differenceReason; }
    public void setDifferenceReason(String differenceReason) { this.differenceReason = differenceReason; }
    public String getCounterId() { return counterId; }
    public void setCounterId(String counterId) { this.counterId = counterId; }
    public String getCountedAt() { return countedAt; }
    public void setCountedAt(String countedAt) { this.countedAt = countedAt; }
    public String getRecountQty() { return recountQty; }
    public void setRecountQty(String recountQty) { this.recountQty = recountQty; }
    public String getRecounterId() { return recounterId; }
    public void setRecounterId(String recounterId) { this.recounterId = recounterId; }
    public String getRecountedAt() { return recountedAt; }
    public void setRecountedAt(String recountedAt) { this.recountedAt = recountedAt; }
    public String getLineStatus() { return lineStatus; }
    public void setLineStatus(String lineStatus) { this.lineStatus = lineStatus; }
}
