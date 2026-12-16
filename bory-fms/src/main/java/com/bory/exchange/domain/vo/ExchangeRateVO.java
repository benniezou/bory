package com.bory.exchange.domain.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Date;

import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * 汇率档案展示对象。
 * <p>
 * 在 md_exchange_rate 基础上联表 md_currency 补齐中文名与符号，
 * 汇率档案页、历史曲线、最新汇率列表共用同一结构。
 * </p>
 *
 * @author bory
 */
public class ExchangeRateVO
{
    /** 主键ID */
    private Long id;

    /** 外币编码 */
    private String currencyCode;

    /** 币种中文名（联表 md_currency） */
    private String currencyNameCn;

    /** 货币符号（联表 md_currency） */
    private String currencySymbol;

    /** 本位币编码 */
    private String baseCurrencyCode;

    /** 汇率类型 */
    private String rateType;

    /** 标准人民币汇率 */
    private BigDecimal exchangeRate;

    /** 生效日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate effectiveDate;

    /** 数据源编码 */
    private String providerCode;

    /** API 原始汇率 */
    private BigDecimal sourceRate;

    /** API 原始基准币种 */
    private String sourceBaseCurrency;

    /** API 获取时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date fetchedAt;

    /** 数据状态：1 有效 / 0 无效 */
    private Integer status;

    /** 是否最新记录 */
    private Integer isLatest;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createTime;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }

    public String getCurrencyNameCn() { return currencyNameCn; }
    public void setCurrencyNameCn(String currencyNameCn) { this.currencyNameCn = currencyNameCn; }

    public String getCurrencySymbol() { return currencySymbol; }
    public void setCurrencySymbol(String currencySymbol) { this.currencySymbol = currencySymbol; }

    public String getBaseCurrencyCode() { return baseCurrencyCode; }
    public void setBaseCurrencyCode(String baseCurrencyCode) { this.baseCurrencyCode = baseCurrencyCode; }

    public String getRateType() { return rateType; }
    public void setRateType(String rateType) { this.rateType = rateType; }

    public BigDecimal getExchangeRate() { return exchangeRate; }
    public void setExchangeRate(BigDecimal exchangeRate) { this.exchangeRate = exchangeRate; }

    public LocalDate getEffectiveDate() { return effectiveDate; }
    public void setEffectiveDate(LocalDate effectiveDate) { this.effectiveDate = effectiveDate; }

    public String getProviderCode() { return providerCode; }
    public void setProviderCode(String providerCode) { this.providerCode = providerCode; }

    public BigDecimal getSourceRate() { return sourceRate; }
    public void setSourceRate(BigDecimal sourceRate) { this.sourceRate = sourceRate; }

    public String getSourceBaseCurrency() { return sourceBaseCurrency; }
    public void setSourceBaseCurrency(String sourceBaseCurrency) { this.sourceBaseCurrency = sourceBaseCurrency; }

    public Date getFetchedAt() { return fetchedAt; }
    public void setFetchedAt(Date fetchedAt) { this.fetchedAt = fetchedAt; }

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }

    public Integer getIsLatest() { return isLatest; }
    public void setIsLatest(Integer isLatest) { this.isLatest = isLatest; }

    public Date getCreateTime() { return createTime; }
    public void setCreateTime(Date createTime) { this.createTime = createTime; }
}
