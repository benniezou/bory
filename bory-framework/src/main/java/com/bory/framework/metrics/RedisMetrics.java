package com.bory.framework.metrics;

/**
 * Redis 缓存运行指标快照（N-189）。
 *
 * <p>数据取自 Redis INFO 的 stats 与 commandstats：hitRate 为命中率百分比
 * （keyspace_hits / (keyspace_hits + keyspace_misses)，保留 1 位小数），
 * avgCommandUsec 为单条命令平均耗时微秒数（commandUsec / commandCalls，保留 1 位小数）。
 * 尚无读写或命令样本时两个比率返回 null，不把没数据报成 0 或 100%；
 * 其余计数为 Redis 实例累计值，重启归零。</p>
 *
 * @author bory
 */
public record RedisMetrics(
        long keyspaceHits,
        long keyspaceMisses,
        Double hitRate,
        long evictedKeys,
        long expiredKeys,
        long commandCalls,
        long commandUsec,
        Double avgCommandUsec)
{
}
