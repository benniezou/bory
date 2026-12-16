package com.bory.gad.purchase.dto;

import java.math.BigDecimal;

/**
 * 物品供应商关联建档 / 修改请求（GAD-02.1.2）。
 *
 * <p>company_id 取登录上下文校验；itemId + supplierId 建档后不可变更（D01 身份字段），
 * 换物品或换供应商请新建关联。
 */
public class ItemSupplierUpsertRequest {

    private Long id;

    private Long companyId;

    private Long itemId;

    private Long supplierId;

    private String supplierItemCode;

    private String supplierItemName;

    /** 参考报价（C2 待裁定：列保留，界面当前价以报价历史派生为准） */
    private BigDecimal quotedPrice;

    /** 1 供应商单位 = N 物品单位，必须 > 0（C3/SV-E04） */
    private BigDecimal itemQtyPerSupplierUnit;

    private String supplierUnitCode;

    private BigDecimal contractPrice;

    private BigDecimal taxRate;

    /** CONTRACT/QUOTE/HISTORY */
    private String priceType;

    private Integer isDefault;

    private Integer isPreferred;

    private String currencyCode;

    private Integer leadTimeDays;

    private String remark;

    /** yyyy-MM-dd */
    private String effectiveFrom;

    /** yyyy-MM-dd */
    private String effectiveTo;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public String getSupplierItemCode() { return supplierItemCode; }
    public void setSupplierItemCode(String supplierItemCode) { this.supplierItemCode = supplierItemCode; }
    public String getSupplierItemName() { return supplierItemName; }
    public void setSupplierItemName(String supplierItemName) { this.supplierItemName = supplierItemName; }
    public BigDecimal getQuotedPrice() { return quotedPrice; }
    public void setQuotedPrice(BigDecimal quotedPrice) { this.quotedPrice = quotedPrice; }
    public BigDecimal getItemQtyPerSupplierUnit() { return itemQtyPerSupplierUnit; }
    public void setItemQtyPerSupplierUnit(BigDecimal itemQtyPerSupplierUnit) { this.itemQtyPerSupplierUnit = itemQtyPerSupplierUnit; }
    public String getSupplierUnitCode() { return supplierUnitCode; }
    public void setSupplierUnitCode(String supplierUnitCode) { this.supplierUnitCode = supplierUnitCode; }
    public BigDecimal getContractPrice() { return contractPrice; }
    public void setContractPrice(BigDecimal contractPrice) { this.contractPrice = contractPrice; }
    public BigDecimal getTaxRate() { return taxRate; }
    public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }
    public String getPriceType() { return priceType; }
    public void setPriceType(String priceType) { this.priceType = priceType; }
    public Integer getIsDefault() { return isDefault; }
    public void setIsDefault(Integer isDefault) { this.isDefault = isDefault; }
    public Integer getIsPreferred() { return isPreferred; }
    public void setIsPreferred(Integer isPreferred) { this.isPreferred = isPreferred; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public Integer getLeadTimeDays() { return leadTimeDays; }
    public void setLeadTimeDays(Integer leadTimeDays) { this.leadTimeDays = leadTimeDays; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(String effectiveFrom) { this.effectiveFrom = effectiveFrom; }
    public String getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(String effectiveTo) { this.effectiveTo = effectiveTo; }
}
