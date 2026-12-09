package com.bory.exchange.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 人民币换算入参。
 * <p>
 * 金额必须走 BigDecimal；effectiveDate 不允许未来日期（业务校验在服务层拦截）。
 * baseCurrencyCode 固定 CNY 语义，保留字段是为了将来扩展其他本位币时前端不必改结构。
 * </p>
 *
 * @author bory
 */
public class ExchangeRateConvertRequest
{
    /** 外币编码（CNY 除外） */
    @NotBlank(message = "币种不能为空")
    private String currencyCode;

    /** 本位币编码，默认 CNY */
    private String baseCurrencyCode = "CNY";

    /** 待换算金额 */
    @NotNull(message = "金额不能为空")
    @DecimalMin(value = "0", message = "金额不能为负数")
    private BigDecimal amount;

    /** 业务日期（取该日或此前最近有效汇率） */
    @NotNull(message = "业务日期不能为空")
    private LocalDate effectiveDate;

    /** 汇率类型，默认 DAILY */
    private String rateType = "DAILY";

    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }

    public String getBaseCurrencyCode() { return baseCurrencyCode; }
    public void setBaseCurrencyCode(String baseCurrencyCode) { this.baseCurrencyCode = baseCurrencyCode; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public LocalDate getEffectiveDate() { return effectiveDate; }
    public void setEffectiveDate(LocalDate effectiveDate) { this.effectiveDate = effectiveDate; }

    public String getRateType() { return rateType; }
    public void setRateType(String rateType) { this.rateType = rateType; }
}
