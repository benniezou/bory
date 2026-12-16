package com.bory.gad.purchase.vo;

/**
 * 库存余额视图（02.2.8 §3.2）：可用 / 现存 / 冻结 / 预留四量分列。
 *
 * <p>availableQty 为库内口径 available_qty（= on_hand − reserved − frozen，02.1.7 冻结三用项）。
 */
public class StockBalanceVO {

    private String id;

    private String companyId;

    private String itemId;

    private String itemCode;

    private String itemName;

    private String specification;

    private String locationId;

    private String lotNo;

    private String unitCode;

    /** 现存数量 on_hand */
    private String onHandQty;

    /** 预留数量 reserved */
    private String reservedQty;

    /** 冻结数量 frozen（含待检隔离 INSPECTION_HOLD / 报废占用 SCRAP_HOLD） */
    private String frozenQty;

    /** 可用数量 available */
    private String availableQty;

    private String averageUnitCost;

    private String inventoryAmount;

    private String lastTransactionAt;

    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getItemId() { return itemId; }
    public void setItemId(String itemId) { this.itemId = itemId; }
    public String getItemCode() { return itemCode; }
    public void setItemCode(String itemCode) { this.itemCode = itemCode; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public String getSpecification() { return specification; }
    public void setSpecification(String specification) { this.specification = specification; }
    public String getLocationId() { return locationId; }
    public void setLocationId(String locationId) { this.locationId = locationId; }
    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public String getOnHandQty() { return onHandQty; }
    public void setOnHandQty(String onHandQty) { this.onHandQty = onHandQty; }
    public String getReservedQty() { return reservedQty; }
    public void setReservedQty(String reservedQty) { this.reservedQty = reservedQty; }
    public String getFrozenQty() { return frozenQty; }
    public void setFrozenQty(String frozenQty) { this.frozenQty = frozenQty; }
    public String getAvailableQty() { return availableQty; }
    public void setAvailableQty(String availableQty) { this.availableQty = availableQty; }
    public String getAverageUnitCost() { return averageUnitCost; }
    public void setAverageUnitCost(String averageUnitCost) { this.averageUnitCost = averageUnitCost; }
    public String getInventoryAmount() { return inventoryAmount; }
    public void setInventoryAmount(String inventoryAmount) { this.inventoryAmount = inventoryAmount; }
    public String getLastTransactionAt() { return lastTransactionAt; }
    public void setLastTransactionAt(String lastTransactionAt) { this.lastTransactionAt = lastTransactionAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
