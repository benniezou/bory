package com.bory.qms.outbox.config;

import java.math.BigDecimal;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 发件箱积压告警阈值（N-183 / BE-24 §8 三档）。
 *
 * <p>每个字段都有代码级默认值，缺配置也能判定——阈值是运维旋钮，不是启动前置条件。
 * 成功率与前三项方向相反：积压、死信、时长是「大于等于即报警」，成功率是「低于即报警」，
 * 因此 {@code successRateWarnPercent} 必须高于 {@code successRateCriticalPercent}。
 *
 * @author bory
 * @date 2026-12-24
 */
@Component
@ConfigurationProperties(prefix = "bory.qms.outbox.alert")
public class QualityOutboxAlertProperties
{
    /** 待发送（PENDING）达到该值即 WARN */
    private long backlogWarn = 50L;

    /** 待发送（PENDING）达到该值即 CRITICAL */
    private long backlogCritical = 500L;

    /** 出现死信即 WARN */
    private long deadWarn = 1L;

    /** 死信达到该值即 CRITICAL */
    private long deadCritical = 20L;

    /** 最早未发送事件滞留秒数达到该值即 WARN */
    private long oldestWarnSeconds = 600L;

    /** 最早未发送事件滞留秒数达到该值即 CRITICAL */
    private long oldestCriticalSeconds = 3600L;

    /** 窗口内成功率低于该值即 WARN（百分数） */
    private BigDecimal successRateWarnPercent = new BigDecimal("99.00");

    /** 窗口内成功率低于该值即 CRITICAL（百分数） */
    private BigDecimal successRateCriticalPercent = new BigDecimal("90.00");

    /** 成功率统计窗口（小时） */
    private int sampleWindowHours = 24;

    public long getBacklogWarn()
    {
        return backlogWarn;
    }

    public void setBacklogWarn(long backlogWarn)
    {
        this.backlogWarn = backlogWarn;
    }

    public long getBacklogCritical()
    {
        return backlogCritical;
    }

    public void setBacklogCritical(long backlogCritical)
    {
        this.backlogCritical = backlogCritical;
    }

    public long getDeadWarn()
    {
        return deadWarn;
    }

    public void setDeadWarn(long deadWarn)
    {
        this.deadWarn = deadWarn;
    }

    public long getDeadCritical()
    {
        return deadCritical;
    }

    public void setDeadCritical(long deadCritical)
    {
        this.deadCritical = deadCritical;
    }

    public long getOldestWarnSeconds()
    {
        return oldestWarnSeconds;
    }

    public void setOldestWarnSeconds(long oldestWarnSeconds)
    {
        this.oldestWarnSeconds = oldestWarnSeconds;
    }

    public long getOldestCriticalSeconds()
    {
        return oldestCriticalSeconds;
    }

    public void setOldestCriticalSeconds(long oldestCriticalSeconds)
    {
        this.oldestCriticalSeconds = oldestCriticalSeconds;
    }

    public BigDecimal getSuccessRateWarnPercent()
    {
        return successRateWarnPercent;
    }

    public void setSuccessRateWarnPercent(BigDecimal successRateWarnPercent)
    {
        this.successRateWarnPercent = successRateWarnPercent;
    }

    public BigDecimal getSuccessRateCriticalPercent()
    {
        return successRateCriticalPercent;
    }

    public void setSuccessRateCriticalPercent(BigDecimal successRateCriticalPercent)
    {
        this.successRateCriticalPercent = successRateCriticalPercent;
    }

    public int getSampleWindowHours()
    {
        return sampleWindowHours;
    }

    public void setSampleWindowHours(int sampleWindowHours)
    {
        this.sampleWindowHours = sampleWindowHours;
    }
}
