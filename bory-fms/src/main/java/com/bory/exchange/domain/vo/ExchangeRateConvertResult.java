package com.bory.exchange.domain.vo;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * 人民币换算结果。
 * <p>
 * 同时返回「使用汇率」与「实际生效日期」，因为业务日期可能落在非交易日，
 * 取到的是此前最近一个有效汇率日；前端需明确展示该日期避免误解。
 * </p>
 *
 * @author bory
 */
public class ExchangeRateConvertResult
{
    /** 外币编码 */
    private String currencyCode;

    /** 币种中文名 */
    private String currencyNameCn;

    /** 本位币编码 */
    private String baseCurrencyCode;

    /** 原始金额 */
    private BigDecimal amount;

    /** 使用的汇率（1 外币 = N 本位币） */
    private BigDecimal exchangeRate;

    /** 换算后金额（按币种 minorUnit 舍入） */
    private BigDecimal convertedAmount;

    /** 汇率类型 */
    private String rateType;

    /** 请求的业务日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate effectiveDate;

    /** 实际命中的汇率生效日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate rateDate;

    /** 数据源编码 */
    private String providerCode;

    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }

    public String getCurrencyNameCn() { return currencyNameCn; }
    public void setCurrencyNameCn(String currencyNameCn) { this.currencyNameCn = currencyNameCn; }

    public String getBaseCurrencyCode() { return baseCurrencyCode; }
    public void setBaseCurrencyCode(String baseCurrencyCode) { this.baseCurrencyCode = baseCurrencyCode; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public BigDecimal getExchangeRate() { return exchangeRate; }
    public void setExchangeRate(BigDecimal exchangeRate) { this.exchangeRate = exchangeRate; }

    public BigDecimal getConvertedAmount() { return convertedAmount; }
    public void setConvertedAmount(BigDecimal convertedAmount) { this.convertedAmount = convertedAmount; }

    public String getRateType() { return rateType; }
    public void setRateType(String rateType) { this.rateType = rateType; }

    public LocalDate getEffectiveDate() { return effectiveDate; }
    public void setEffectiveDate(LocalDate effectiveDate) { this.effectiveDate = effectiveDate; }

    public LocalDate getRateDate() { return rateDate; }
    public void setRateDate(LocalDate rateDate) { this.rateDate = rateDate; }

    public String getProviderCode() { return providerCode; }
    public void setProviderCode(String providerCode) { this.providerCode = providerCode; }
}
