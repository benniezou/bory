package com.bory.exchange.domain.dto;

import java.time.LocalDate;

import com.bory.common.core.domain.BaseEntity;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * 汇率档案 / 同步记录分页查询条件。
 * <p>
 * 分页参数由 RuoYi 的 startPage() 从请求 pageNum/pageSize 解析，
 * 本对象只承载业务过滤条件。
 * </p>
 *
 * @author bory
 */
public class ExchangeRateQuery extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 币种编码 */
    private String currencyCode;

    /** 汇率类型 */
    private String rateType;

    /** 数据源编码 */
    private String providerCode;

    /** 生效日期起 */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;

    /** 生效日期止 */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;

    /** 同步批次状态过滤（同步记录页使用） */
    private String syncStatus;

    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }

    public String getRateType() { return rateType; }
    public void setRateType(String rateType) { this.rateType = rateType; }

    public String getProviderCode() { return providerCode; }
    public void setProviderCode(String providerCode) { this.providerCode = providerCode; }

    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }

    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }

    public String getSyncStatus() { return syncStatus; }
    public void setSyncStatus(String syncStatus) { this.syncStatus = syncStatus; }
}
