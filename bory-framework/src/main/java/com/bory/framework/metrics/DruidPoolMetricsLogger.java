package com.bory.framework.metrics;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Druid 连接池指标摘要日志（BORY-12-0369 ② / Q314）。
 *
 * <p>按固定间隔汇总本 JVM 各 Druid 池的使用率与等待/回收计数：常态 INFO，
 * 使用率达到阈值（默认 80%）或出现等待线程时升级为 WARN。连接池属于本节点进程，
 * 不走 {@code bory.scheduler.enabled} 节点收敛（非调度节点同样需要观测自己的池）。
 * 采集或输出异常只记 WARN，不向外抛错污染调度器。</p>
 *
 * @author bory
 */
@Component
public class DruidPoolMetricsLogger
{
    private static final Logger log = LoggerFactory.getLogger(DruidPoolMetricsLogger.class);

    static final String SUMMARY_TAG = "Druid 连接池摘要";

    static final String ALERT_TAG = "Druid 连接池告警";

    private final DruidPoolMetricsCollector collector;

    private final boolean enabled;

    private final int warnUsagePercent;

    public DruidPoolMetricsLogger(DruidPoolMetricsCollector collector,
            @Value("${bory.monitor.pool-summary.enabled:true}") boolean enabled,
            @Value("${bory.monitor.pool-summary.warn-usage-percent:80}") int warnUsagePercent)
    {
        this.collector = collector;
        this.enabled = enabled;
        this.warnUsagePercent = warnUsagePercent;
    }

    @Scheduled(fixedDelayString = "${bory.monitor.pool-summary.interval-ms:60000}",
            initialDelayString = "${bory.monitor.pool-summary.initial-delay-ms:30000}")
    public void logPoolSummary()
    {
        if (!enabled)
        {
            return;
        }
        try
        {
            List<DruidPoolMetrics> snapshots = collector.collect();
            for (DruidPoolMetrics metrics : snapshots)
            {
                if (needWarn(metrics))
                {
                    log.warn(alertLine(metrics));
                }
                else
                {
                    log.info(summaryLine(metrics));
                }
            }
        }
        catch (Exception e)
        {
            log.warn("Druid 连接池摘要输出失败：{}", e.getMessage());
        }
    }

    boolean needWarn(DruidPoolMetrics metrics)
    {
        boolean usageAlert = metrics.maxActive() > 0
                && (long) metrics.activeCount() * 100 >= (long) warnUsagePercent * metrics.maxActive();
        return usageAlert || metrics.waitThreadCount() > 0;
    }

    static String summaryLine(DruidPoolMetrics metrics)
    {
        return SUMMARY_TAG + " [" + metrics.name() + "] " + detail(metrics);
    }

    String alertLine(DruidPoolMetrics metrics)
    {
        return ALERT_TAG + " [" + metrics.name() + "] 使用率达到 " + warnUsagePercent + "% 或存在等待线程："
                + detail(metrics);
    }

    static String detail(DruidPoolMetrics m)
    {
        return "active=" + m.activeCount() + "/" + m.maxActive()
                + " usage=" + m.usagePercent() + "%"
                + " idle=" + m.poolingCount()
                + " minIdle=" + m.minIdle()
                + " waitThreads=" + m.waitThreadCount()
                + " waitCount=" + m.waitCount()
                + " waitMs=" + m.waitMillis()
                + " activePeak=" + m.activePeak()
                + " poolingPeak=" + m.poolingPeak()
                + " create=" + m.createCount()
                + " destroy=" + m.destroyCount()
                + " connect=" + m.connectCount()
                + " close=" + m.closeCount()
                + " error=" + m.errorCount()
                + " abandoned=" + m.removeAbandonedCount()
                + " recycle=" + m.recycleCount();
    }
}
