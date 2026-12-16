package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 行政物品档案（表 gad_item）。
 *
 * <p>不继承 {@code common.domain.StdEntity}：本表审计列是 created_by / created_at，
 * 不是平台 create_by / create_time，继承会写出不存在的列。
 */
@TableName("gad_item")
public class Item implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("category_id")
    private Long categoryId;

    @TableField("category_name_snapshot")
    private String categoryNameSnapshot;

    @TableField("item_code")
    private String itemCode;

    @TableField("item_name")
    private String itemName;

    @TableField("alias_names")
    private String aliasNames;

    @TableField("specification")
    private String specification;

    @TableField("brand")
    private String brand;

    @TableField("unit_code")
    private String unitCode;

    @TableField("purchase_unit_code")
    private String purchaseUnitCode;

    @TableField("stock_unit_code")
    private String stockUnitCode;

    @TableField("purchase_conversion")
    private BigDecimal purchaseConversion;

    @TableField("item_type")
    private String itemType;

    @TableField("inventory_control")
    private Integer inventoryControl;

    @TableField("lot_control")
    private Integer lotControl;

    @TableField("quality_control")
    private Integer qualityControl;

    @TableField("min_stock_qty")
    private BigDecimal minStockQty;

    @TableField("max_stock_qty")
    private BigDecimal maxStockQty;

    @TableField("safety_stock_qty")
    private BigDecimal safetyStockQty;

    @TableField("default_price")
    private BigDecimal defaultPrice;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("description")
    private String description;

    @TableField("usage_scene")
    private String usageScene;

    @TableField("status")
    private String status;

    @TableField("confirm_status")
    private String confirmStatus;

    @TableField("submitted_by")
    private Long submittedBy;

    @TableField("submitted_at")
    private LocalDateTime submittedAt;

    @TableField("confirmed_by")
    private Long confirmedBy;

    @TableField("confirmed_at")
    private LocalDateTime confirmedAt;

    @TableField("confirm_remark")
    private String confirmRemark;

    @TableField("suspend_reason")
    private String suspendReason;

    @TableField("created_from")
    private String createdFrom;

    @TableField("source_bill_id")
    private Long sourceBillId;

    @TableField("superseded_by_item_id")
    private Long supersededByItemId;

    @TableField("name_normalized")
    private String nameNormalized;

    @TableField("spec_normalized")
    private String specNormalized;

    @TableField("stock_managed_changed_at")
    private LocalDateTime stockManagedChangedAt;

    @Version
    @TableField("version_no")
    private Integer versionNo;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_by")
    private Long updatedBy;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    @TableLogic(value = "0", delval = "2")
    @TableField("del_flag")
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public String getCategoryNameSnapshot() { return categoryNameSnapshot; }
    public void setCategoryNameSnapshot(String categoryNameSnapshot) { this.categoryNameSnapshot = categoryNameSnapshot; }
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
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getConfirmStatus() { return confirmStatus; }
    public void setConfirmStatus(String confirmStatus) { this.confirmStatus = confirmStatus; }
    public Long getSubmittedBy() { return submittedBy; }
    public void setSubmittedBy(Long submittedBy) { this.submittedBy = submittedBy; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public Long getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(Long confirmedBy) { this.confirmedBy = confirmedBy; }
    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getConfirmRemark() { return confirmRemark; }
    public void setConfirmRemark(String confirmRemark) { this.confirmRemark = confirmRemark; }
    public String getSuspendReason() { return suspendReason; }
    public void setSuspendReason(String suspendReason) { this.suspendReason = suspendReason; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
    public String getCreatedFrom() { return createdFrom; }
    public void setCreatedFrom(String createdFrom) { this.createdFrom = createdFrom; }
    public Long getSourceBillId() { return sourceBillId; }
    public void setSourceBillId(Long sourceBillId) { this.sourceBillId = sourceBillId; }
    public Long getSupersededByItemId() { return supersededByItemId; }
    public void setSupersededByItemId(Long supersededByItemId) { this.supersededByItemId = supersededByItemId; }
    public String getNameNormalized() { return nameNormalized; }
    public void setNameNormalized(String nameNormalized) { this.nameNormalized = nameNormalized; }
    public String getSpecNormalized() { return specNormalized; }
    public void setSpecNormalized(String specNormalized) { this.specNormalized = specNormalized; }
    public LocalDateTime getStockManagedChangedAt() { return stockManagedChangedAt; }
    public void setStockManagedChangedAt(LocalDateTime stockManagedChangedAt) { this.stockManagedChangedAt = stockManagedChangedAt; }
}
