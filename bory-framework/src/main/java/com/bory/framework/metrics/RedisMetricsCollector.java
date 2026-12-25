package com.bory.framework.metrics;

import java.util.Properties;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.stereotype.Component;

/**
 * Redis 缓存指标采集（N-189）。
 *
 * <p>仅读取 Redis INFO 的 stats 与 commandstats 区段，不扫描键空间、不执行 KEYS/SCAN：
 * 输出命中率、键驱逐数与命令平均耗时。读取失败时关闭连接后原样抛出。</p>
 *
 * @author bory
 */
@Component
public class RedisMetricsCollector
{
    private final RedisConnectionFactory connectionFactory;

    public RedisMetricsCollector(RedisConnectionFactory connectionFactory)
    {
        this.connectionFactory = connectionFactory;
    }

    /**
     * 采集当前 Redis 实例的缓存指标快照。
     */
    public RedisMetrics collect()
    {
        RedisConnection connection = connectionFactory.getConnection();
        try
        {
            Properties stats = safeInfo(connection.serverCommands().info("stats"));
            Properties commandStats = safeInfo(connection.serverCommands().info("commandstats"));
            return snapshot(stats, commandStats);
        }
        finally
        {
            connection.close();
        }
    }

    static RedisMetrics snapshot(Properties stats, Properties commandStats)
    {
        long hits = longProperty(stats, "keyspace_hits");
        long misses = longProperty(stats, "keyspace_misses");
        long evicted = longProperty(stats, "evicted_keys");
        long expired = longProperty(stats, "expired_keys");
        long commandCalls = 0L;
        long commandUsec = 0L;
        if (commandStats != null)
        {
            for (String name : commandStats.stringPropertyNames())
            {
                if (!name.startsWith("cmdstat_"))
                {
                    continue;
                }
                String value = commandStats.getProperty(name);
                commandCalls += longToken(value, "calls=");
                commandUsec += longToken(value, "usec=");
            }
        }
        Double hitRate = hits + misses > 0
                ? Math.round(hits * 1000.0 / (hits + misses)) / 10.0
                : null;
        Double avgCommandUsec = commandCalls > 0
                ? Math.round(commandUsec * 10.0 / commandCalls) / 10.0
                : null;
        return new RedisMetrics(hits, misses, hitRate, evicted, expired, commandCalls, commandUsec, avgCommandUsec);
    }

    private static Properties safeInfo(Properties properties)
    {
        return properties == null ? new Properties() : properties;
    }

    private static long longProperty(Properties properties, String key)
    {
        return properties == null ? 0L : parseLong(properties.getProperty(key));
    }

    private static long longToken(String value, String prefix)
    {
        if (value == null)
        {
            return 0L;
        }
        for (String token : value.split(","))
        {
            String trimmed = token.trim();
            if (trimmed.startsWith(prefix))
            {
                return parseLong(trimmed.substring(prefix.length()));
            }
        }
        return 0L;
    }

    private static long parseLong(String raw)
    {
        if (raw == null)
        {
            return 0L;
        }
        try
        {
            return Long.parseLong(raw.trim());
        }
        catch (NumberFormatException e)
        {
            return 0L;
        }
    }
}
