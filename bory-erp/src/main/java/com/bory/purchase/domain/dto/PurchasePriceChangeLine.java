package com.bory.purchase.domain.dto;

import java.math.BigDecimal;

/**
 * 价格变化单行：某「物料 + 供应商 + 币别」序列在某月的调价事件（环比）。
 * <p>
 * previousPrice 为上月末时点价（可为窗口前的基线价）；无上月基线时为 null，
 * 对应 changeAmount/changeRate 也为 null。price 为按计价数量基数
 * （price_unit_qty）与含税标志（tax_included）口径的报价原值。
 */
public class PurchasePriceChangeLine
{
    /** 调价期间：yyyy-MM */
    private String period;

    private Long materialId;

    private String materialCode;

    private String materialName;

    private Long supplierId;

    private String supplierName;

    private String currency;

    /** 价格类型：AGREEMENT / SPOT / SPECIAL */
    private String priceType;

    /** 上月末时点价，无基线为 null */
    private BigDecimal previousPrice;

    /** 本月末时点价 */
    private BigDecimal currentPrice;

    /** 环比涨跌额 = current - previous，无基线为 null */
    private BigDecimal changeAmount;

    /** 环比涨跌率（0-100 百分数口径的带符号值，2 位小数），无基线或基线为 0 为 null */
    private BigDecimal changeRate;

    /** 计价数量基数（100 表示每 100 单位报价） */
    private BigDecimal priceUnitQty;

    /** 是否含税：0 不含税 1 含税 */
    private Integer taxIncluded;

    public String getPeriod()
    {
        return period;
    }

    public void setPeriod(String period)
    {
        this.period = period;
    }

    public Long getMaterialId()
    {
        return materialId;
    }

    public void setMaterialId(Long materialId)
    {
        this.materialId = materialId;
    }

    public String getMaterialCode()
    {
        return materialCode;
    }

    public void setMaterialCode(String materialCode)
    {
        this.materialCode = materialCode;
    }

    public String getMaterialName()
    {
        return materialName;
    }

    public void setMaterialName(String materialName)
    {
        this.materialName = materialName;
    }

    public Long getSupplierId()
    {
        return supplierId;
    }

    public void setSupplierId(Long supplierId)
    {
        this.supplierId = supplierId;
    }

    public String getSupplierName()
    {
        return supplierName;
    }

    public void setSupplierName(String supplierName)
    {
        this.supplierName = supplierName;
    }

    public String getCurrency()
    {
        return currency;
    }

    public void setCurrency(String currency)
    {
        this.currency = currency;
    }

    public String getPriceType()
    {
        return priceType;
    }

    public void setPriceType(String priceType)
    {
        this.priceType = priceType;
    }

    public BigDecimal getPreviousPrice()
    {
        return previousPrice;
    }

    public void setPreviousPrice(BigDecimal previousPrice)
    {
        this.previousPrice = previousPrice;
    }

    public BigDecimal getCurrentPrice()
    {
        return currentPrice;
    }

    public void setCurrentPrice(BigDecimal currentPrice)
    {
        this.currentPrice = currentPrice;
    }

    public BigDecimal getChangeAmount()
    {
        return changeAmount;
    }

    public void setChangeAmount(BigDecimal changeAmount)
    {
        this.changeAmount = changeAmount;
    }

    public BigDecimal getChangeRate()
    {
        return changeRate;
    }

    public void setChangeRate(BigDecimal changeRate)
    {
        this.changeRate = changeRate;
    }

    public BigDecimal getPriceUnitQty()
    {
        return priceUnitQty;
    }

    public void setPriceUnitQty(BigDecimal priceUnitQty)
    {
        this.priceUnitQty = priceUnitQty;
    }

    public Integer getTaxIncluded()
    {
        return taxIncluded;
    }

    public void setTaxIncluded(Integer taxIncluded)
    {
        this.taxIncluded = taxIncluded;
    }
}
