package com.bory.gad.purchase.vo;

/**
 * 行政采购申请明细出参（GAD-02.1.3 §2.2）。
 *
 * <p>数量链全量出参（requested/approved/assigned/purchased/ordered/received/stocked/
 * delivered/cancelled），本切片只写 requested 与 cancelled，其余由后续单据回写。
 * 物品快照字段在物品停用后仍展示原值（F5）。
 */
public class RequisitionLineVO {

    private String id;

    private String requestId;

    private Integer lineNo;

    private String itemId;

    private String itemCode;

    private String itemName;

    private String categoryId;

    private String categoryName;

    private String itemType;

    private Integer inventoryControl;

    private Integer qualityControl;

    private String needReview;

    private String specification;

    /** STOCK/DELIVERY/NON_STOCK */
    private String lineType;

    private String unitCode;

    private String stockUnitCode;

    private String conversionFactor;

    private String requestedQty;

    private String approvedQty;

    private String assignedQty;

    private String purchasedQty;

    private String orderedQty;

    private String receivedQty;

    private String stockedQty;

    private String deliveredQty;

    private String cancelledQty;

    private String estimatedPrice;

    private String estimatedAmount;

    private String taxRate;

    private String preferredSupplierId;

    /** 本行交付地点（G1；主单默认值回填后的实际值） */
    private String deliveryLocationId;

    /** 明细需求日期 yyyy-MM-dd（D05） */
    private String requiredDate;

    /** 明细附件引用：JSON 数组字符串（D06/G9） */
    private String attachmentIds;

    private String purchaseOrderRef;

    private String purchaseOrderId;

    /** PENDING/ORDERED/PARTIAL/COMPLETED/CANCELLED */
    private String lineStatus;

    /** NONE/PARTIAL/FULL */
    private String deliveryProgress;

    private String remark;

    private String createdAt;

    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public String getItemId() { return itemId; }
    public void setItemId(String itemId) { this.itemId = itemId; }
    public String getItemCode() { return itemCode; }
    public void setItemCode(String itemCode) { this.itemCode = itemCode; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public String getCategoryId() { return categoryId; }
    public void setCategoryId(String categoryId) { this.categoryId = categoryId; }
    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
    public String getItemType() { return itemType; }
    public void setItemType(String itemType) { this.itemType = itemType; }
    public Integer getInventoryControl() { return inventoryControl; }
    public void setInventoryControl(Integer inventoryControl) { this.inventoryControl = inventoryControl; }
    public Integer getQualityControl() { return qualityControl; }
    public void setQualityControl(Integer qualityControl) { this.qualityControl = qualityControl; }
    public String getNeedReview() { return needReview; }
    public void setNeedReview(String needReview) { this.needReview = needReview; }
    public String getSpecification() { return specification; }
    public void setSpecification(String specification) { this.specification = specification; }
    public String getLineType() { return lineType; }
    public void setLineType(String lineType) { this.lineType = lineType; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public String getStockUnitCode() { return stockUnitCode; }
    public void setStockUnitCode(String stockUnitCode) { this.stockUnitCode = stockUnitCode; }
    public String getConversionFactor() { return conversionFactor; }
    public void setConversionFactor(String conversionFactor) { this.conversionFactor = conversionFactor; }
    public String getRequestedQty() { return requestedQty; }
    public void setRequestedQty(String requestedQty) { this.requestedQty = requestedQty; }
    public String getApprovedQty() { return approvedQty; }
    public void setApprovedQty(String approvedQty) { this.approvedQty = approvedQty; }
    public String getAssignedQty() { return assignedQty; }
    public void setAssignedQty(String assignedQty) { this.assignedQty = assignedQty; }
    public String getPurchasedQty() { return purchasedQty; }
    public void setPurchasedQty(String purchasedQty) { this.purchasedQty = purchasedQty; }
    public String getOrderedQty() { return orderedQty; }
    public void setOrderedQty(String orderedQty) { this.orderedQty = orderedQty; }
    public String getReceivedQty() { return receivedQty; }
    public void setReceivedQty(String receivedQty) { this.receivedQty = receivedQty; }
    public String getStockedQty() { return stockedQty; }
    public void setStockedQty(String stockedQty) { this.stockedQty = stockedQty; }
    public String getDeliveredQty() { return deliveredQty; }
    public void setDeliveredQty(String deliveredQty) { this.deliveredQty = deliveredQty; }
    public String getCancelledQty() { return cancelledQty; }
    public void setCancelledQty(String cancelledQty) { this.cancelledQty = cancelledQty; }
    public String getEstimatedPrice() { return estimatedPrice; }
    public void setEstimatedPrice(String estimatedPrice) { this.estimatedPrice = estimatedPrice; }
    public String getEstimatedAmount() { return estimatedAmount; }
    public void setEstimatedAmount(String estimatedAmount) { this.estimatedAmount = estimatedAmount; }
    public String getTaxRate() { return taxRate; }
    public void setTaxRate(String taxRate) { this.taxRate = taxRate; }
    public String getPreferredSupplierId() { return preferredSupplierId; }
    public void setPreferredSupplierId(String preferredSupplierId) { this.preferredSupplierId = preferredSupplierId; }
    public String getDeliveryLocationId() { return deliveryLocationId; }
    public void setDeliveryLocationId(String deliveryLocationId) { this.deliveryLocationId = deliveryLocationId; }
    public String getRequiredDate() { return requiredDate; }
    public void setRequiredDate(String requiredDate) { this.requiredDate = requiredDate; }
    public String getAttachmentIds() { return attachmentIds; }
    public void setAttachmentIds(String attachmentIds) { this.attachmentIds = attachmentIds; }
    public String getPurchaseOrderRef() { return purchaseOrderRef; }
    public void setPurchaseOrderRef(String purchaseOrderRef) { this.purchaseOrderRef = purchaseOrderRef; }
    public String getPurchaseOrderId() { return purchaseOrderId; }
    public void setPurchaseOrderId(String purchaseOrderId) { this.purchaseOrderId = purchaseOrderId; }
    public String getLineStatus() { return lineStatus; }
    public void setLineStatus(String lineStatus) { this.lineStatus = lineStatus; }
    public String getDeliveryProgress() { return deliveryProgress; }
    public void setDeliveryProgress(String deliveryProgress) { this.deliveryProgress = deliveryProgress; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
