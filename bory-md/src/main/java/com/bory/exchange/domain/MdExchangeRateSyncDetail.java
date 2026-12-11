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
 * 汇率同步明细，对应数据库表 md_exchange_rate_sync_detail。
 * <p>
 * 每个币种一行结果：SUCCESS 时回填 exchangeRateId 关联汇率档案，
 * FAILED / SKIPPED 时记录原因，用于回答「某天哪些币种成功、哪些失败、原始汇率多少」。
 * </p>
 *
 * @author bory
 */
@TableName("md_exchange_rate_sync_detail")
public class MdExchangeRateSyncDetail
{
    /** 主键ID（雪花） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 同步批次ID */
    private Long syncId;

    /** 币种 */
    private String currencyCode;

    /** API 原始汇率 */
    private BigDecimal sourceRate;

    /** 标准化后的人民币汇率 */
    private BigDecimal normalizedRate;

    /** 生效日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate effectiveDate;

    /** 结果状态：SUCCESS / FAILED / SKIPPED */
    private String resultStatus;

    /** 成功写入的汇率档案ID */
    private Long exchangeRateId;

    /** 失败原因 */
    private String errorMessage;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Date createTime;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getSyncId() { return syncId; }
    public void setSyncId(Long syncId) { this.syncId = syncId; }

    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }

    public BigDecimal getSourceRate() { return sourceRate; }
    public void setSourceRate(BigDecimal sourceRate) { this.sourceRate = sourceRate; }

    public BigDecimal getNormalizedRate() { return normalizedRate; }
    public void setNormalizedRate(BigDecimal normalizedRate) { this.normalizedRate = normalizedRate; }

    public LocalDate getEffectiveDate() { return effectiveDate; }
    public void setEffectiveDate(LocalDate effectiveDate) { this.effectiveDate = effectiveDate; }

    public String getResultStatus() { return resultStatus; }
    public void setResultStatus(String resultStatus) { this.resultStatus = resultStatus; }

    public Long getExchangeRateId() { return exchangeRateId; }
    public void setExchangeRateId(Long exchangeRateId) { this.exchangeRateId = exchangeRateId; }

    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }

    public Date getCreateTime() { return createTime; }
    public void setCreateTime(Date createTime) { this.createTime = createTime; }
}
