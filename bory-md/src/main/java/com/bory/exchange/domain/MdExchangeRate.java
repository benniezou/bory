package com.bory.exchange.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 历史汇率档案，对应数据库表 md_exchange_rate。
 * <p>
 * 追加式存档：同一 (币种, 本金位币, 类型, 生效日期, 数据源) 只允许一行，
 * 唯一键 uk_rate_snapshot 做幂等；出现新日期只追加，不覆盖旧记录。
 * exchangeRate 是标准化后的「1 单位外币 = N 人民币」；sourceRate 保留 API 原始报价，
 * 两者一并存档便于核对数据源口径。
 * </p>
 *
 * @author bory
 */
@TableName("md_exchange_rate")
public class MdExchangeRate
{
    /** 主键ID（雪花） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 外币编码 */
    private String currencyCode;

    /** 本位币编码，默认 CNY */
    private String baseCurrencyCode;

    /** 汇率类型：DAILY / PERIOD_END / MONTH_AVG */
    private String rateType;

    /** 标准人民币汇率（1 外币 = N 本位币） */
    private BigDecimal exchangeRate;

    /** 生效日期（取 API 返回日期，不是同步日期） */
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

    /** 是否该 (币种,类型,数据源) 下最新记录：仅用于展示，不作为历史查询条件 */
    private Integer isLatest;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Date createTime;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }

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

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    public Date getCreateTime() { return createTime; }
    public void setCreateTime(Date createTime) { this.createTime = createTime; }
}
