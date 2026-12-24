package com.bory.gad.purchase.vo;

/** 执行明细出参（金额链各要素独立返回，不做派生混算；缺失即 null）。 */
public class PurchaseExecutionItemVO {

    private String id;

    private String executionId;

    private String taskItemId;

    private String requestLineId;

    private String itemId;

    private String itemCodeSnapshot;

    private String itemNameSnapshot;

    private String specificationSnapshot;

    private String unitCode;

    private String stockUnitCode;

    private String conversionFactor;

    private String purchasedQty;

    private String stockQty;

    private String unitPrice;

    private String amount;

    private String currencyCode;

    private String supplierItemCode;

    private String lineType;

    private String remark;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getExecutionId() { return executionId; }
    public void setExecutionId(String executionId) { this.executionId = executionId; }
    public String getTaskItemId() { return taskItemId; }
    public void setTaskItemId(String taskItemId) { this.taskItemId = taskItemId; }
    public String getRequestLineId() { return requestLineId; }
    public void setRequestLineId(String requestLineId) { this.requestLineId = requestLineId; }
    public String getItemId() { return itemId; }
    public void setItemId(String itemId) { this.itemId = itemId; }
    public String getItemCodeSnapshot() { return itemCodeSnapshot; }
    public void setItemCodeSnapshot(String itemCodeSnapshot) { this.itemCodeSnapshot = itemCodeSnapshot; }
    public String getItemNameSnapshot() { return itemNameSnapshot; }
    public void setItemNameSnapshot(String itemNameSnapshot) { this.itemNameSnapshot = itemNameSnapshot; }
    public String getSpecificationSnapshot() { return specificationSnapshot; }
    public void setSpecificationSnapshot(String specificationSnapshot) { this.specificationSnapshot = specificationSnapshot; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public String getStockUnitCode() { return stockUnitCode; }
    public void setStockUnitCode(String stockUnitCode) { this.stockUnitCode = stockUnitCode; }
    public String getConversionFactor() { return conversionFactor; }
    public void setConversionFactor(String conversionFactor) { this.conversionFactor = conversionFactor; }
    public String getPurchasedQty() { return purchasedQty; }
    public void setPurchasedQty(String purchasedQty) { this.purchasedQty = purchasedQty; }
    public String getStockQty() { return stockQty; }
    public void setStockQty(String stockQty) { this.stockQty = stockQty; }
    public String getUnitPrice() { return unitPrice; }
    public void setUnitPrice(String unitPrice) { this.unitPrice = unitPrice; }
    public String getAmount() { return amount; }
    public void setAmount(String amount) { this.amount = amount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getSupplierItemCode() { return supplierItemCode; }
    public void setSupplierItemCode(String supplierItemCode) { this.supplierItemCode = supplierItemCode; }
    public String getLineType() { return lineType; }
    public void setLineType(String lineType) { this.lineType = lineType; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
