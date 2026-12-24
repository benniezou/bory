package com.bory.qms.outbox.domain;

import java.math.BigDecimal;
import java.util.Date;

/**
 * 发件箱积压指标快照（N-183 / BE-24 §8）。
 *
 * <p>七个 §8 指标依次为：{@code pending}（待发送数）、{@code oldestUnconsumedSeconds}（最早未发送时长）、
 * {@code failed}（失败次数）、{@code retryTotal}（重试次数）、{@code dead}（死信量）、
 * {@code successRatePercent}（成功率）、{@code idempotentConflictCount}（幂等冲突数）；
 * {@code processing} 与 {@code success} 是分档中间量，{@code level} 是 §8 三档判定结果。
 *
 * <p>有意不含 {@code payloadJson} 与 {@code lastError}：指标出口只给水位，报文体与错误正文属详情出口。
 *
 * @author bory
 * @date 2026-12-24
 */
public class OutboxBacklogMetrics
{
    private long pending;

    private long processing;

    private long failed;

    private long dead;

    private long success;

    private long retryTotal;

    private Long oldestUnconsumedSeconds;

    private BigDecimal successRatePercent;

    private long idempotentConflictCount;

    private String level;

    private int sampleWindowHours;

    private Date sampledAt;

    public long getPending()
    {
        return pending;
    }

    public void setPending(long pending)
    {
        this.pending = pending;
    }

    public long getProcessing()
    {
        return processing;
    }

    public void setProcessing(long processing)
    {
        this.processing = processing;
    }

    public long getFailed()
    {
        return failed;
    }

    public void setFailed(long failed)
    {
        this.failed = failed;
    }

    public long getDead()
    {
        return dead;
    }

    public void setDead(long dead)
    {
        this.dead = dead;
    }

    public long getSuccess()
    {
        return success;
    }

    public void setSuccess(long success)
    {
        this.success = success;
    }

    public long getRetryTotal()
    {
        return retryTotal;
    }

    public void setRetryTotal(long retryTotal)
    {
        this.retryTotal = retryTotal;
    }

    public Long getOldestUnconsumedSeconds()
    {
        return oldestUnconsumedSeconds;
    }

    public void setOldestUnconsumedSeconds(Long oldestUnconsumedSeconds)
    {
        this.oldestUnconsumedSeconds = oldestUnconsumedSeconds;
    }

    public BigDecimal getSuccessRatePercent()
    {
        return successRatePercent;
    }

    public void setSuccessRatePercent(BigDecimal successRatePercent)
    {
        this.successRatePercent = successRatePercent;
    }

    public long getIdempotentConflictCount()
    {
        return idempotentConflictCount;
    }

    public void setIdempotentConflictCount(long idempotentConflictCount)
    {
        this.idempotentConflictCount = idempotentConflictCount;
    }

    public String getLevel()
    {
        return level;
    }

    public void setLevel(String level)
    {
        this.level = level;
    }

    public int getSampleWindowHours()
    {
        return sampleWindowHours;
    }

    public void setSampleWindowHours(int sampleWindowHours)
    {
        this.sampleWindowHours = sampleWindowHours;
    }

    public Date getSampledAt()
    {
        return sampledAt;
    }

    public void setSampledAt(Date sampledAt)
    {
        this.sampledAt = sampledAt;
    }
}
