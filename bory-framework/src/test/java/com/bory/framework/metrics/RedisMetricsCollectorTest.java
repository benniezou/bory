package com.bory.framework.metrics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.RedisServerCommands;

/**
 * N-189：缓存指标采集只读取 INFO stats/commandstats，输出命中率、驱逐数与命令平均耗时。
 */
class RedisMetricsCollectorTest
{
    @Test
    @DisplayName("按 Redis INFO stats/commandstats 计算命中率、驱逐数和命令平均耗时")
    void collectComputesHitRateEvictionAndCommandDuration()
    {
        Properties stats = new Properties();
        stats.setProperty("keyspace_hits", "900");
        stats.setProperty("keyspace_misses", "100");
        stats.setProperty("evicted_keys", "7");
        stats.setProperty("expired_keys", "3");
        Properties commandStats = new Properties();
        commandStats.setProperty("cmdstat_get",
                "calls=4,usec=100,usec_per_call=25.00,rejected_calls=0,failed_calls=0");
        commandStats.setProperty("cmdstat_set",
                "calls=6,usec=500,usec_per_call=83.33,rejected_calls=0,failed_calls=0");
        StubFactory stub = new StubFactory(stats, commandStats);

        RedisMetrics metrics = new RedisMetricsCollector(stub.factory).collect();

        assertEquals(900L, metrics.keyspaceHits());
        assertEquals(100L, metrics.keyspaceMisses());
        assertEquals(90.0, metrics.hitRate());
        assertEquals(7L, metrics.evictedKeys());
        assertEquals(3L, metrics.expiredKeys());
        assertEquals(10L, metrics.commandCalls());
        assertEquals(600L, metrics.commandUsec());
        assertEquals(60.0, metrics.avgCommandUsec());
        assertEquals(List.of("stats", "commandstats"), stub.sections);
        assertEquals(1, stub.closeCount.get());
    }

    @Test
    @DisplayName("命中率与命令平均耗时保留 1 位小数")
    void ratesAreRoundedToOneDecimal()
    {
        Properties stats = new Properties();
        stats.setProperty("keyspace_hits", "2");
        stats.setProperty("keyspace_misses", "1");
        Properties commandStats = new Properties();
        commandStats.setProperty("cmdstat_get", "calls=3,usec=100,usec_per_call=33.33");

        RedisMetrics metrics = new RedisMetricsCollector(new StubFactory(stats, commandStats).factory).collect();

        assertEquals(66.7, metrics.hitRate());
        assertEquals(33.3, metrics.avgCommandUsec());
    }

    @Test
    @DisplayName("无读写或命令样本时命中率与平均耗时返回 null 而非 0")
    void emptySamplesYieldNullRates()
    {
        Properties stats = new Properties();
        stats.setProperty("keyspace_hits", "0");
        stats.setProperty("keyspace_misses", "0");
        stats.setProperty("evicted_keys", "0");
        Properties commandStats = new Properties();
        commandStats.setProperty("cmdstat_get", "calls=0,usec=0,usec_per_call=0.00");

        RedisMetrics metrics = new RedisMetricsCollector(new StubFactory(stats, commandStats).factory).collect();

        assertNull(metrics.hitRate());
        assertEquals(0L, metrics.commandCalls());
        assertEquals(0L, metrics.commandUsec());
        assertNull(metrics.avgCommandUsec());
    }

    @Test
    @DisplayName("缺失、畸形字段按 0 处理且不抛异常")
    void malformedOrMissingPropertiesAreTolerated()
    {
        Properties stats = new Properties();
        stats.setProperty("keyspace_hits", "bad");
        Properties commandStats = new Properties();
        commandStats.setProperty("cmdstat_get", "calls=x,usec=y");
        commandStats.setProperty("cmdstat_del", "calls=1,usec=8");
        commandStats.setProperty("other_key", "calls=99,usec=99");

        RedisMetrics metrics = new RedisMetricsCollector(new StubFactory(stats, commandStats).factory).collect();

        assertEquals(0L, metrics.keyspaceHits());
        assertEquals(0L, metrics.keyspaceMisses());
        assertNull(metrics.hitRate());
        assertEquals(1L, metrics.commandCalls());
        assertEquals(8L, metrics.commandUsec());
        assertEquals(8.0, metrics.avgCommandUsec());
        assertEquals(0L, metrics.evictedKeys());
    }

    @Test
    @DisplayName("INFO 读取失败时仍关闭连接并向上抛出原异常")
    void connectionIsClosedWhenInfoFails()
    {
        StubFactory stub = new StubFactory(new Properties(), new Properties());
        stub.failure = new IllegalStateException("redis down");
        RedisMetricsCollector collector = new RedisMetricsCollector(stub.factory);

        IllegalStateException ex = assertThrows(IllegalStateException.class, collector::collect);

        assertEquals("redis down", ex.getMessage());
        assertEquals(1, stub.closeCount.get());
        assertEquals(List.of("stats"), stub.sections);
    }

    private static class StubFactory
    {
        final List<String> sections = new ArrayList<>();
        final AtomicInteger closeCount = new AtomicInteger();
        final RedisConnectionFactory factory;
        RuntimeException failure;

        StubFactory(Properties stats, Properties commandStats)
        {
            RedisServerCommands serverCommands = (RedisServerCommands) Proxy.newProxyInstance(
                    RedisServerCommands.class.getClassLoader(),
                    new Class<?>[] { RedisServerCommands.class },
                    (proxy, method, args) -> {
                        if ("info".equals(method.getName()))
                        {
                            String section = args == null || args.length == 0 ? "" : String.valueOf(args[0]);
                            sections.add(section);
                            if (failure != null)
                            {
                                throw failure;
                            }
                            if ("stats".equals(section))
                            {
                                return stats;
                            }
                            if ("commandstats".equals(section))
                            {
                                return commandStats;
                            }
                            return new Properties();
                        }
                        return defaultValue(method.getReturnType());
                    });
            RedisConnection connection = (RedisConnection) Proxy.newProxyInstance(
                    RedisConnection.class.getClassLoader(),
                    new Class<?>[] { RedisConnection.class },
                    (proxy, method, args) -> {
                        if ("serverCommands".equals(method.getName()))
                        {
                            return serverCommands;
                        }
                        if ("close".equals(method.getName()))
                        {
                            closeCount.incrementAndGet();
                            return null;
                        }
                        return defaultValue(method.getReturnType());
                    });
            factory = (RedisConnectionFactory) Proxy.newProxyInstance(
                    RedisConnectionFactory.class.getClassLoader(),
                    new Class<?>[] { RedisConnectionFactory.class },
                    (proxy, method, args) -> {
                        if ("getConnection".equals(method.getName()))
                        {
                            return connection;
                        }
                        return defaultValue(method.getReturnType());
                    });
        }

        private static Object defaultValue(Class<?> type)
        {
            if (type == boolean.class)
            {
                return false;
            }
            if (type == int.class)
            {
                return 0;
            }
            if (type == long.class)
            {
                return 0L;
            }
            return null;
        }
    }
}
