package com.bory.framework.metrics;

/**
 * Druid 连接池运行指标快照（BORY-12-0369 ② / Q314）。
 *
 * <p>usagePercent = activeCount / maxActive，保留 1 位小数；maxActive 未就绪（≤0）时取 0。
 * 除 active/pooling/waitThreads 为瞬时值外，其余计数为池运行以来的累计值，重启归零。</p>
 *
 * @author bory
 */
public record DruidPoolMetrics(
        String name,
        int activeCount,
        int poolingCount,
        int maxActive,
        int minIdle,
        double usagePercent,
        int waitThreadCount,
        long waitCount,
        long waitMillis,
        int activePeak,
        int poolingPeak,
        long createCount,
        long destroyCount,
        long connectCount,
        long closeCount,
        long errorCount,
        long removeAbandonedCount,
        long recycleCount)
{
}
