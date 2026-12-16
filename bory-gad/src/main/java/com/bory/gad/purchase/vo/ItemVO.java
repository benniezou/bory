package com.bory.gad.purchase.vo;

import java.math.BigDecimal;
import java.util.List;

/**
 * 物品档案出参。
 *
 * <p>ID 一律 String：雪花 ID 超出 JS 安全整数范围，直出 Number 会丢精度。
 * 金额/数量同样按字符串口径给前端，避免二次舍入。
 */
public class ItemVO {

    private String id;

    private String companyId;

    private String categoryId;

    private String categoryName;

    private String itemCode;

    private String itemName;

    private String aliasNames;

    private String specification;

    private String brand;

    private String unitCode;

    private String purchaseUnitCode;

    private String stockUnitCode;

    private String purchaseConversion;

    private String itemType;

    private Integer inventoryControl;

    private Integer lotControl;

    private Integer qualityControl;

    private String minStockQty;

    private String maxStockQty;

    private String safetyStockQty;

    private String defaultPrice;

    private String currencyCode;

    private String description;

    private String usageScene;

    private String status;

    private String confirmStatus;

    private String submittedBy;

    private String submittedByName;

    private String submittedAt;

    private String confirmedBy;

    private String confirmedByName;

    private String confirmedAt;

    private String confirmRemark;

    private String suspendReason;

    /** 建档入口 FORMAL/PURCHASE_QUICK（02.1.1 §6.3 Q3） */
    private String createdFrom;

    private String sourceBillId;

    private String supersededByItemId;

    private String createdBy;

    private String createdByName;

    private String createdAt;

    private String updatedBy;

    private String updatedByName;

    private String updatedAt;

    private Integer version;

    /** 服务端计算的可执行动作，前端按钮显隐的唯一依据 */
    private List<String> availableActions;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getCategoryId() { return categoryId; }
    public void setCategoryId(String categoryId) { this.categoryId = categoryId; }
    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
    public String getItemCode() { return itemCode; }
    public void setItemCode(String itemCode) { this.itemCode = itemCode; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public String getAliasNames() { return aliasNames; }
    public void setAliasNames(String aliasNames) { this.aliasNames = aliasNames; }
    public String getSpecification() { return specification; }
    public void setSpecification(String specification) { this.specification = specification; }
    public String getBrand() { return brand; }
    public void setBrand(String brand) { this.brand = brand; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public String getPurchaseUnitCode() { return purchaseUnitCode; }
    public void setPurchaseUnitCode(String purchaseUnitCode) { this.purchaseUnitCode = purchaseUnitCode; }
    public String getStockUnitCode() { return stockUnitCode; }
    public void setStockUnitCode(String stockUnitCode) { this.stockUnitCode = stockUnitCode; }
    public String getPurchaseConversion() { return purchaseConversion; }
    public void setPurchaseConversion(String purchaseConversion) { this.purchaseConversion = purchaseConversion; }
    public String getItemType() { return itemType; }
    public void setItemType(String itemType) { this.itemType = itemType; }
    public Integer getInventoryControl() { return inventoryControl; }
    public void setInventoryControl(Integer inventoryControl) { this.inventoryControl = inventoryControl; }
    public Integer getLotControl() { return lotControl; }
    public void setLotControl(Integer lotControl) { this.lotControl = lotControl; }
    public Integer getQualityControl() { return qualityControl; }
    public void setQualityControl(Integer qualityControl) { this.qualityControl = qualityControl; }
    public String getMinStockQty() { return minStockQty; }
    public void setMinStockQty(String minStockQty) { this.minStockQty = minStockQty; }
    public String getMaxStockQty() { return maxStockQty; }
    public void setMaxStockQty(String maxStockQty) { this.maxStockQty = maxStockQty; }
    public String getSafetyStockQty() { return safetyStockQty; }
    public void setSafetyStockQty(String safetyStockQty) { this.safetyStockQty = safetyStockQty; }
    public String getDefaultPrice() { return defaultPrice; }
    public void setDefaultPrice(String defaultPrice) { this.defaultPrice = defaultPrice; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getUsageScene() { return usageScene; }
    public void setUsageScene(String usageScene) { this.usageScene = usageScene; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getConfirmStatus() { return confirmStatus; }
    public void setConfirmStatus(String confirmStatus) { this.confirmStatus = confirmStatus; }
    public String getSubmittedBy() { return submittedBy; }
    public void setSubmittedBy(String submittedBy) { this.submittedBy = submittedBy; }
    public String getSubmittedByName() { return submittedByName; }
    public void setSubmittedByName(String submittedByName) { this.submittedByName = submittedByName; }
    public String getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(String submittedAt) { this.submittedAt = submittedAt; }
    public String getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(String confirmedBy) { this.confirmedBy = confirmedBy; }
    public String getConfirmedByName() { return confirmedByName; }
    public void setConfirmedByName(String confirmedByName) { this.confirmedByName = confirmedByName; }
    public String getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(String confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getConfirmRemark() { return confirmRemark; }
    public void setConfirmRemark(String confirmRemark) { this.confirmRemark = confirmRemark; }
    public String getCreatedFrom() { return createdFrom; }
    public void setCreatedFrom(String createdFrom) { this.createdFrom = createdFrom; }
    public String getSourceBillId() { return sourceBillId; }
    public void setSourceBillId(String sourceBillId) { this.sourceBillId = sourceBillId; }
    public String getSupersededByItemId() { return supersededByItemId; }
    public void setSupersededByItemId(String supersededByItemId) { this.supersededByItemId = supersededByItemId; }
    public String getSuspendReason() { return suspendReason; }
    public void setSuspendReason(String suspendReason) { this.suspendReason = suspendReason; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedByName() { return createdByName; }
    public void setCreatedByName(String createdByName) { this.createdByName = createdByName; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public String getUpdatedByName() { return updatedByName; }
    public void setUpdatedByName(String updatedByName) { this.updatedByName = updatedByName; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public List<String> getAvailableActions() { return availableActions; }
    public void setAvailableActions(List<String> availableActions) { this.availableActions = availableActions; }
}
