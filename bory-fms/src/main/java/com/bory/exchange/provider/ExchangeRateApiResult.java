package com.bory.exchange.provider;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 数据源返回的一次汇率快照（已从各家 JSON 格式解析为统一结构）。
 *
 * @author bory
 */
public class ExchangeRateApiResult
{
    /** 数据源编码 */
    private String providerCode;

    /** API 基准币种（如 Frankfurter 固定 USD） */
    private String baseCurrency;

    /** 数据源声明的生效日期 */
    private LocalDate effectiveDate;

    /** 实际获取时间 */
    private Date fetchedAt = new Date();

    /** 币种 -> 「1 单位币种 = N 单位基准币种」的报价 */
    private Map<String, BigDecimal> rates = new LinkedHashMap<>();

    public String getProviderCode() { return providerCode; }
    public void setProviderCode(String providerCode) { this.providerCode = providerCode; }

    public String getBaseCurrency() { return baseCurrency; }
    public void setBaseCurrency(String baseCurrency) { this.baseCurrency = baseCurrency; }

    public LocalDate getEffectiveDate() { return effectiveDate; }
    public void setEffectiveDate(LocalDate effectiveDate) { this.effectiveDate = effectiveDate; }

    public Date getFetchedAt() { return fetchedAt; }
    public void setFetchedAt(Date fetchedAt) { this.fetchedAt = fetchedAt; }

    public Map<String, BigDecimal> getRates() { return rates; }
    public void setRates(Map<String, BigDecimal> rates) { this.rates = rates; }
}
