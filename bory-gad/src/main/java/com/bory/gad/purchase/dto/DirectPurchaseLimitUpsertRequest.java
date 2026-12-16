package com.bory.gad.purchase.dto;

import java.math.BigDecimal;

/** 直接采购限额配置请求（02.1.5 §4 三重授权载体）。 */
public class DirectPurchaseLimitUpsertRequest {

    private Long id;

    private Long companyId;

    private Integer version;

    private String limitName;

    /** 授权角色标识（三重校验之一，必填） */
    private String roleKey;

    /** 适用物品分类；NULL=全部分类 */
    private Long categoryId;

    /** 单笔上限（三重校验之一，必填 &gt;0） */
    private BigDecimal maxSingleAmount;

    /** 同一经办人自然月累计上限（可空=不校验） */
    private BigDecimal maxMonthlyAmount;

    /** 同供应商+分类 30 日滚动累计上限（可空=按单笔口径） */
    private BigDecimal maxSupplierDailyAmount;

    private String currencyCode;

    /** yyyy-MM-dd，必填 */
    private String effectiveFrom;

    /** yyyy-MM-dd，可空=长期 */
    private String effectiveTo;

    /** 授权依据说明 */
    private String reason;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getLimitName() { return limitName; }
    public void setLimitName(String limitName) { this.limitName = limitName; }
    public String getRoleKey() { return roleKey; }
    public void setRoleKey(String roleKey) { this.roleKey = roleKey; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public BigDecimal getMaxSingleAmount() { return maxSingleAmount; }
    public void setMaxSingleAmount(BigDecimal maxSingleAmount) { this.maxSingleAmount = maxSingleAmount; }
    public BigDecimal getMaxMonthlyAmount() { return maxMonthlyAmount; }
    public void setMaxMonthlyAmount(BigDecimal maxMonthlyAmount) { this.maxMonthlyAmount = maxMonthlyAmount; }
    public BigDecimal getMaxSupplierDailyAmount() { return maxSupplierDailyAmount; }
    public void setMaxSupplierDailyAmount(BigDecimal maxSupplierDailyAmount) { this.maxSupplierDailyAmount = maxSupplierDailyAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(String effectiveFrom) { this.effectiveFrom = effectiveFrom; }
    public String getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(String effectiveTo) { this.effectiveTo = effectiveTo; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
