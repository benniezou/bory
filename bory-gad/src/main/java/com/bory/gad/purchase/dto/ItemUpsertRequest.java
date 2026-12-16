package com.bory.gad.purchase.dto;

import java.math.BigDecimal;

/** 物品建档/修改请求：审计字段与公司归属由服务端写入，不接受前端传值。 */
public class ItemUpsertRequest {

    private Long id;

    private Long companyId;

    private Long categoryId;

    private String itemCode;

    private String itemName;

    private String aliasNames;

    private String specification;

    private String brand;

    private String unitCode;

    private String purchaseUnitCode;

    private String stockUnitCode;

    private BigDecimal purchaseConversion;

    private String itemType;

    private Integer inventoryControl;

    private Integer lotControl;

    private Integer qualityControl;

    private BigDecimal minStockQty;

    private BigDecimal maxStockQty;

    private BigDecimal safetyStockQty;

    private BigDecimal defaultPrice;

    private String currencyCode;

    private String description;

    private String usageScene;

    /** 乐观锁版本（修改必填，取详情返回值） */
    /** 快速新增来源单据（请购单ID），仅入口 B 使用 */
    private Long sourceBillId;

    private Integer version;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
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
    public BigDecimal getPurchaseConversion() { return purchaseConversion; }
    public void setPurchaseConversion(BigDecimal purchaseConversion) { this.purchaseConversion = purchaseConversion; }
    public String getItemType() { return itemType; }
    public void setItemType(String itemType) { this.itemType = itemType; }
    public Integer getInventoryControl() { return inventoryControl; }
    public void setInventoryControl(Integer inventoryControl) { this.inventoryControl = inventoryControl; }
    public Integer getLotControl() { return lotControl; }
    public void setLotControl(Integer lotControl) { this.lotControl = lotControl; }
    public Integer getQualityControl() { return qualityControl; }
    public void setQualityControl(Integer qualityControl) { this.qualityControl = qualityControl; }
    public BigDecimal getMinStockQty() { return minStockQty; }
    public void setMinStockQty(BigDecimal minStockQty) { this.minStockQty = minStockQty; }
    public BigDecimal getMaxStockQty() { return maxStockQty; }
    public void setMaxStockQty(BigDecimal maxStockQty) { this.maxStockQty = maxStockQty; }
    public BigDecimal getSafetyStockQty() { return safetyStockQty; }
    public void setSafetyStockQty(BigDecimal safetyStockQty) { this.safetyStockQty = safetyStockQty; }
    public BigDecimal getDefaultPrice() { return defaultPrice; }
    public void setDefaultPrice(BigDecimal defaultPrice) { this.defaultPrice = defaultPrice; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getUsageScene() { return usageScene; }
    public void setUsageScene(String usageScene) { this.usageScene = usageScene; }
    public Long getSourceBillId() { return sourceBillId; }
    public void setSourceBillId(Long sourceBillId) { this.sourceBillId = sourceBillId; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
}
