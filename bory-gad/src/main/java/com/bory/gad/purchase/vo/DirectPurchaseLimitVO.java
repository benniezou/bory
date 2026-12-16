package com.bory.gad.purchase.vo;

/** 零星采购限额出参（三重约束：角色 + 分类 + 金额上限）。 */
public class DirectPurchaseLimitVO {

    private String id;

    private String companyId;

    private String limitName;

    private String roleKey;

    private String categoryName;

    private String categoryId;

    private String maxSingleAmount;

    private String maxMonthlyAmount;

    private String maxSupplierDailyAmount;

    private String currencyCode;

    private String effectiveFrom;

    private String effectiveTo;

    private String status;

    private String reason;

    private Integer version;

    private String createdBy;

    private String createdAt;

    private String updatedBy;

    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getLimitName() { return limitName; }
    public void setLimitName(String limitName) { this.limitName = limitName; }
    public String getRoleKey() { return roleKey; }
    public void setRoleKey(String roleKey) { this.roleKey = roleKey; }
    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
    public String getCategoryId() { return categoryId; }
    public void setCategoryId(String categoryId) { this.categoryId = categoryId; }
    public String getMaxSingleAmount() { return maxSingleAmount; }
    public void setMaxSingleAmount(String maxSingleAmount) { this.maxSingleAmount = maxSingleAmount; }
    public String getMaxMonthlyAmount() { return maxMonthlyAmount; }
    public void setMaxMonthlyAmount(String maxMonthlyAmount) { this.maxMonthlyAmount = maxMonthlyAmount; }
    public String getMaxSupplierDailyAmount() { return maxSupplierDailyAmount; }
    public void setMaxSupplierDailyAmount(String maxSupplierDailyAmount) { this.maxSupplierDailyAmount = maxSupplierDailyAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(String effectiveFrom) { this.effectiveFrom = effectiveFrom; }
    public String getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(String effectiveTo) { this.effectiveTo = effectiveTo; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
