package com.bory.exchange.domain.vo;

import java.time.LocalDate;
import java.util.List;

import com.bory.exchange.domain.MdExchangeRateSync;
import com.bory.exchange.domain.MdExchangeRateSyncDetail;

/**
 * 汇率同步状态快照，供同步记录页顶部汇总与手工触发后轮询。
 * <p>
 * running=true 时前端禁用「立即同步」按钮；
 * latestBatch 携带最近一次批次及明细，lastSuccess 用于展示最近成功时间；
 * skippedOnly 标记最近批次是否全部因已存在跳过，lastWrittenDate 为汇率表内最近生效日期。
 * </p>
 *
 * @author bory
 */
public class SyncStatusVO
{
    /** 是否存在进行中的批次 */
    private Boolean running;

    /** 最近一次批次（任意状态） */
    private MdExchangeRateSync latestBatch;

    /** 最近一次批次明细 */
    private List<MdExchangeRateSyncDetail> latestDetails;

    /** 最近一次成功批次（含部分成功 PARTIAL） */
    private MdExchangeRateSync lastSuccess;

    /** 已启用币种数量（同步候选集） */
    private Integer currencyCount;

    /** 当前启用的数据源编码 */
    private String providerCode;

    /** 最近一次批次是否全部因已存在跳过（无新写入） */
    private Boolean skippedOnly;

    /** 汇率档案表内最大生效日期（最近实际写入日期） */
    private LocalDate lastWrittenDate;

    public Boolean getRunning() { return running; }
    public void setRunning(Boolean running) { this.running = running; }

    public MdExchangeRateSync getLatestBatch() { return latestBatch; }
    public void setLatestBatch(MdExchangeRateSync latestBatch) { this.latestBatch = latestBatch; }

    public List<MdExchangeRateSyncDetail> getLatestDetails() { return latestDetails; }
    public void setLatestDetails(List<MdExchangeRateSyncDetail> latestDetails) { this.latestDetails = latestDetails; }

    public MdExchangeRateSync getLastSuccess() { return lastSuccess; }
    public void setLastSuccess(MdExchangeRateSync lastSuccess) { this.lastSuccess = lastSuccess; }

    public Integer getCurrencyCount() { return currencyCount; }
    public void setCurrencyCount(Integer currencyCount) { this.currencyCount = currencyCount; }

    public String getProviderCode() { return providerCode; }
    public void setProviderCode(String providerCode) { this.providerCode = providerCode; }

    public Boolean getSkippedOnly() { return skippedOnly; }
    public void setSkippedOnly(Boolean skippedOnly) { this.skippedOnly = skippedOnly; }

    public LocalDate getLastWrittenDate() { return lastWrittenDate; }
    public void setLastWrittenDate(LocalDate lastWrittenDate) { this.lastWrittenDate = lastWrittenDate; }
}
