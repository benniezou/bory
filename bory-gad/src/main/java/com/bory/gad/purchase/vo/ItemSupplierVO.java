package com.bory.gad.purchase.vo;

/**
 * 物品供应商关联出参（GAD-02.1.2）。
 *
 * <p>item/supplier 名称随快照冗余出参，供列表直接渲染（F5 口径：物品停用后仍显示）。
 * currentEffectiveQuotation 给"当前参考报价"（F1 待裁定 C2：界面价以报价历史有效最低价派生）。
 */
public class ItemSupplierVO {

    private String id;

    private String companyId;

    private String itemId;

    private String itemCode;

    private String itemName;

    private String supplierId;

    private String supplierCode;

    private String supplierName;

    private String supplierItemCode;

    private String supplierItemName;

    private String quotedPrice;

    private String itemQtyPerSupplierUnit;

    private String supplierUnitCode;

    private String contractPrice;

    private String taxRate;

    /** CONTRACT/QUOTE/HISTORY */
    private String priceType;

    private String sourceQuotationId;

    private Integer isDefault;

    private Integer isPreferred;

    private String currencyCode;

    private Integer leadTimeDays;

    /** PENDING/ACTIVE/SUSPENDED/TERMINATED */
    private String status;

    private String effectiveFrom;

    private String effectiveTo;

    private String terminatedAt;

    private String terminateReason;

    private String remark;

    private String createdBy;

    private String createdAt;

    private String updatedBy;

    private String updatedAt;

    /** 服务端计算的可执行动作（VIEW/EDIT/CONFIRM/SUSPEND/RESUME/CLOSE…） */
    private java.util.List<String> availableActions;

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
    public String getSupplierId() { return supplierId; }
    public void setSupplierId(String supplierId) { this.supplierId = supplierId; }
    public String getSupplierCode() { return supplierCode; }
    public void setSupplierCode(String supplierCode) { this.supplierCode = supplierCode; }
    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }
    public String getSupplierItemCode() { return supplierItemCode; }
    public void setSupplierItemCode(String supplierItemCode) { this.supplierItemCode = supplierItemCode; }
    public String getSupplierItemName() { return supplierItemName; }
    public void setSupplierItemName(String supplierItemName) { this.supplierItemName = supplierItemName; }
    public String getQuotedPrice() { return quotedPrice; }
    public void setQuotedPrice(String quotedPrice) { this.quotedPrice = quotedPrice; }
    public String getItemQtyPerSupplierUnit() { return itemQtyPerSupplierUnit; }
    public void setItemQtyPerSupplierUnit(String itemQtyPerSupplierUnit) { this.itemQtyPerSupplierUnit = itemQtyPerSupplierUnit; }
    public String getSupplierUnitCode() { return supplierUnitCode; }
    public void setSupplierUnitCode(String supplierUnitCode) { this.supplierUnitCode = supplierUnitCode; }
    public String getContractPrice() { return contractPrice; }
    public void setContractPrice(String contractPrice) { this.contractPrice = contractPrice; }
    public String getTaxRate() { return taxRate; }
    public void setTaxRate(String taxRate) { this.taxRate = taxRate; }
    public String getPriceType() { return priceType; }
    public void setPriceType(String priceType) { this.priceType = priceType; }
    public String getSourceQuotationId() { return sourceQuotationId; }
    public void setSourceQuotationId(String sourceQuotationId) { this.sourceQuotationId = sourceQuotationId; }
    public Integer getIsDefault() { return isDefault; }
    public void setIsDefault(Integer isDefault) { this.isDefault = isDefault; }
    public Integer getIsPreferred() { return isPreferred; }
    public void setIsPreferred(Integer isPreferred) { this.isPreferred = isPreferred; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public Integer getLeadTimeDays() { return leadTimeDays; }
    public void setLeadTimeDays(Integer leadTimeDays) { this.leadTimeDays = leadTimeDays; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(String effectiveFrom) { this.effectiveFrom = effectiveFrom; }
    public String getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(String effectiveTo) { this.effectiveTo = effectiveTo; }
    public String getTerminatedAt() { return terminatedAt; }
    public void setTerminatedAt(String terminatedAt) { this.terminatedAt = terminatedAt; }
    public String getTerminateReason() { return terminateReason; }
    public void setTerminateReason(String terminateReason) { this.terminateReason = terminateReason; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public java.util.List<String> getAvailableActions() { return availableActions; }
    public void setAvailableActions(java.util.List<String> availableActions) { this.availableActions = availableActions; }
}
