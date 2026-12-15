package com.bory.framework.metrics;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.util.List;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * BORY-12-0369 ②：池摘要周期日志的分级、阈值判定与异常隔离。
 */
class DruidPoolMetricsLoggerTest
{
    private Logger poolLogger;
    private ListAppender<ILoggingEvent> appender;

    @BeforeEach
    void setUp()
    {
        poolLogger = (Logger) LoggerFactory.getLogger(DruidPoolMetricsLogger.class);
        appender = new ListAppender<>();
        appender.start();
        poolLogger.addAppender(appender);
    }

    @AfterEach
    void tearDown()
    {
        poolLogger.detachAppender(appender);
    }

    private static DruidPoolMetrics metrics(String name, int active, int maxActive, int waitThreads)
    {
        double usagePercent = maxActive > 0 ? Math.round(active * 1000.0 / maxActive) / 10.0 : 0.0;
        return new DruidPoolMetrics(name, active, maxActive - active, maxActive, 10, usagePercent,
                waitThreads, 3L, 120L, active, maxActive, 10L, 0L, 20L, 20L, 0L, 0L, 0L);
    }

    private static DruidPoolMetricsLogger loggerOf(DruidPoolMetricsCollector collector, boolean enabled, int warnPercent)
    {
        return new DruidPoolMetricsLogger(collector, enabled, warnPercent);
    }

    private static DruidPoolMetricsCollector collectorOf(DruidPoolMetrics... snapshots)
    {
        return new DruidPoolMetricsCollector(null)
        {
            @Override
            public List<DruidPoolMetrics> collect()
            {
                return List.of(snapshots);
            }
        };
    }

    @Test
    @DisplayName("低于阈值且无等待线程输出 INFO 摘要（含使用率与累计计数）")
    void normalUsageLogsInfoSummary()
    {
        DruidPoolMetrics m = metrics("MASTER", 2, 20, 0);
        loggerOf(collectorOf(m), true, 80).logPoolSummary();

        assertEquals(1, appender.list.size());
        ILoggingEvent event = appender.list.get(0);
        assertEquals(Level.INFO, event.getLevel());
        assertEquals(DruidPoolMetricsLogger.summaryLine(m), event.getFormattedMessage());
        assertTrue(event.getFormattedMessage().startsWith("Druid 连接池摘要 [MASTER] "));
        assertTrue(event.getFormattedMessage().contains("active=2/20"));
        assertTrue(event.getFormattedMessage().contains("usage=10.0%"));
        assertTrue(event.getFormattedMessage().contains("abandoned=0"));
    }

    @Test
    @DisplayName("使用率达到阈值（含刚好等于 80%）升级 WARN 告警")
    void usageAtOrAboveThresholdLogsWarn()
    {
        DruidPoolMetrics below = metrics("MASTER", 15, 20, 0);
        DruidPoolMetrics equal = metrics("MASTER", 16, 20, 0);
        DruidPoolMetrics exactNoRounding = metrics("MASTER", 4, 5, 0);

        loggerOf(collectorOf(below), true, 80).logPoolSummary();
        assertEquals(Level.INFO, appender.list.get(0).getLevel());

        appender.list.clear();
        loggerOf(collectorOf(equal, exactNoRounding), true, 80).logPoolSummary();
        assertEquals(2, appender.list.size());
        assertEquals(Level.WARN, appender.list.get(0).getLevel());
        assertEquals(Level.WARN, appender.list.get(1).getLevel());
        assertTrue(appender.list.get(0).getFormattedMessage().startsWith("Druid 连接池告警 [MASTER] "));
        assertTrue(appender.list.get(0).getFormattedMessage().contains("使用率达到 80%"));
        assertTrue(appender.list.get(0).getFormattedMessage().contains("usage=80.0%"));
        assertTrue(appender.list.get(1).getFormattedMessage().contains("usage=80.0%"));
    }

    @Test
    @DisplayName("使用率低但存在等待线程同样升级 WARN")
    void waitThreadsAloneTriggersWarn()
    {
        DruidPoolMetrics m = metrics("SLAVE", 1, 20, 2);

        loggerOf(collectorOf(m), true, 80).logPoolSummary();

        assertEquals(1, appender.list.size());
        assertEquals(Level.WARN, appender.list.get(0).getLevel());
        assertTrue(appender.list.get(0).getFormattedMessage().contains("waitThreads=2"));
    }

    @Test
    @DisplayName("关闭开关时不输出任何摘要")
    void disabledLoggerEmitsNothing()
    {
        loggerOf(collectorOf(metrics("MASTER", 20, 20, 3)), false, 80).logPoolSummary();

        assertTrue(appender.list.isEmpty());
    }

    @Test
    @DisplayName("采集异常被吞掉并记 WARN，不向调度器外抛")
    void collectFailureIsCaughtAndLogged()
    {
        DruidPoolMetricsCollector broken = new DruidPoolMetricsCollector(null)
        {
            @Override
            public List<DruidPoolMetrics> collect()
            {
                throw new IllegalStateException("boom");
            }
        };

        assertDoesNotThrow(() -> loggerOf(broken, true, 80).logPoolSummary());

        assertEquals(1, appender.list.size());
        assertEquals(Level.WARN, appender.list.get(0).getLevel());
        assertEquals("Druid 连接池摘要输出失败：boom", appender.list.get(0).getFormattedMessage());
    }

    @Test
    @DisplayName("调度注解使用可配置占位符（默认 60s 间隔 / 30s 首延）")
    void scheduledAnnotationUsesConfigurablePlaceholders() throws Exception
    {
        Method method = DruidPoolMetricsLogger.class.getMethod("logPoolSummary");
        Scheduled scheduled = method.getAnnotation(Scheduled.class);

        assertNotNull(scheduled);
        assertEquals("${bory.monitor.pool-summary.interval-ms:60000}", scheduled.fixedDelayString());
        assertEquals("${bory.monitor.pool-summary.initial-delay-ms:30000}", scheduled.initialDelayString());
    }
}
