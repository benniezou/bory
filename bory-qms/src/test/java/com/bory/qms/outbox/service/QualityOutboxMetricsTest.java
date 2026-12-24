package com.bory.qms.outbox.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.apache.ibatis.annotations.Select;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

import com.bory.qms.outbox.config.QualityOutboxAlertProperties;
import com.bory.qms.outbox.domain.IntegrationOutbox;
import com.bory.qms.outbox.domain.OutboxBacklogMetrics;
import com.bory.qms.outbox.mapper.IntegrationOutboxMapper;
import com.bory.qms.outbox.service.impl.QualityOutboxServiceImpl;

/**
 * N-183：发件箱积压必须有一个可读出口。
 *
 * <p>BE-24 §8 的七个指标（待发送数 / 最早未发送时长 / 失败次数 / 重试次数 / 死信量 /
 * 成功率 / 幂等冲突数）此前一个都没有：QMS 侧只有按 publishStatus 过滤的分页查询且无控制器，
 * 唯一可见性是 ERP 消费者的一行 log.warn。这里补齐只读指标 + §8 三档（正常/警告/严重）。
 *
 * <p>口径：积压量是瞬时水位（gauge），因此 pending/failed/dead 取全表当前状态；
 * 成功率是窗口内的终态占比，窗口外的历史不参与。「最早未发送时长」只认 PENDING/FAILED——
 * PROCESSING 由消费侧按 staleBefore 回收，属另一条自愈路径。
 */
class QualityOutboxMetricsTest
{
    @Test
    void summarySqlCarriesEveryFieldTheSevenMetricsNeed()
    {
        String sql = compactSqlOf("selectStatusSummary");

        assertTrue(sql.contains("GROUP BY publish_status"), "汇总未按 publish_status 分组，无法分档计数: " + sql);
        assertTrue(sql.contains("target_system = #{targetSystem}"),
                "汇总未按 target_system 收窄，会把别的系统的事件算进 ERP 积压: " + sql);
        assertTrue(Pattern.compile("(?i)sum\\(\\s*created_at\\s*>=\\s*#\\{since}").matcher(sql).find(),
                "缺窗口内终态计数，成功率只能拿全量历史算: " + sql);
        assertTrue(Pattern.compile("(?i)min\\(case\\s+when\\s+publish_status\\s+in\\s*\\(\\s*'pending',\\s*'failed'\\s*\\)")
                .matcher(sql).find(), "最早未发送时长未限定 PENDING/FAILED: " + sql);
        assertTrue(Pattern.compile("(?i)sum\\(retry_count\\)").matcher(sql).find(),
                "重试次数指标缺 SUM(retry_count): " + sql);
    }

    /** 与 ERP 侧 WriteTimeFunctionConsistencyTest 同口径：注解 SQL 用 sysdate()，不用 now()。 */
    @Test
    void databaseTimeUsesSysdate()
    {
        String sql = compactSqlOf("selectDatabaseTime");

        assertTrue(Pattern.compile("(?i)select\\s+sysdate\\(\\)").matcher(sql).find(),
                "采样时间应取数据库时钟 sysdate()，否则「最早未发送时长」混用两套时钟: " + sql);
    }

    @Test
    void collectMapsSummaryRowsToTheSevenMetrics() throws Exception
    {
        Date dbNow = Date.from(java.time.Instant.parse("2026-12-24T10:00:00Z"));
        IntegrationOutboxMapper mapper = mock(IntegrationOutboxMapper.class);
        when(mapper.selectStatusSummary(anyString(), any(Date.class))).thenReturn(List.of(
                row("PENDING", 7L, 7L, 3L, Timestamp.from(dbNow.toInstant().minus(Duration.ofMinutes(42)))),
                row("PROCESSING", 2L, 2L, 0L, null),
                row("FAILED", 4L, 4L, 11L, Timestamp.from(dbNow.toInstant().minus(Duration.ofMinutes(5)))),
                row("DEAD", 6L, 6L, 30L, null),
                row("SUCCESS", 90L, 80L, 0L, null)));
        when(mapper.selectDatabaseTime()).thenReturn(dbNow);
        QualityOutboxMetricsCollector collector = collectorWith(mapper, conflictingService(3));

        OutboxBacklogMetrics metrics = collector.collect();

        assertEquals(7L, metrics.getPending(), "待发送数");
        assertEquals(2L, metrics.getProcessing(), "处理中数");
        assertEquals(4L, metrics.getFailed(), "失败次数（当前可重试 FAILED）");
        assertEquals(6L, metrics.getDead(), "死信量");
        assertEquals(44L, metrics.getRetryTotal(), "重试次数应为各状态 SUM(retry_count) 之和（3+0+11+30+0）");
        assertEquals(2520L, metrics.getOldestUnconsumedSeconds(),
                "最早未发送时长应取 PENDING/FAILED 里最早的 created_at 相对数据库时钟的秒差");
        assertEquals(3L, metrics.getIdempotentConflictCount(), "幂等冲突数应来自入队侧计数器");
        assertEquals(new BigDecimal("88.89"), metrics.getSuccessRatePercent(),
                "成功率 = 窗口内 SUCCESS / 窗口内终态（80 / (80+4+6)）");
        assertEquals(dbNow, metrics.getSampledAt(), "上报必须带采样时刻，否则阈值判定无法复核");
    }

    /** 窗口内没有终态事件时，成功率是「无从判定」而不是虚假的 100%。 */
    @Test
    void successRateStaysNullWhenTheWindowHasNoTerminalEvents() throws Exception
    {
        Date dbNow = new Date();
        IntegrationOutboxMapper mapper = mock(IntegrationOutboxMapper.class);
        when(mapper.selectStatusSummary(anyString(), any(Date.class))).thenReturn(List.of(
                row("PENDING", 1L, 1L, 0L, Timestamp.from(dbNow.toInstant()))));
        when(mapper.selectDatabaseTime()).thenReturn(dbNow);

        OutboxBacklogMetrics metrics = collectorWith(mapper, conflictingService(0)).collect();

        assertNull(metrics.getSuccessRatePercent(), "窗口内无终态事件却给出成功率，等于把「没数据」报成「全成功」");
        assertEquals(QualityOutboxMetricsCollector.NORMAL, metrics.getLevel());
    }

    @Test
    void classifyTakesTheWorstBreachedTier()
    {
        QualityOutboxAlertProperties props = new QualityOutboxAlertProperties();

        assertEquals(QualityOutboxMetricsCollector.NORMAL,
                QualityOutboxMetricsCollector.classify(1L, 0L, 60L, new BigDecimal("99.90"), props));
        assertEquals(QualityOutboxMetricsCollector.WARN,
                QualityOutboxMetricsCollector.classify(props.getBacklogWarn(), 0L, 60L, new BigDecimal("99.90"), props),
                "积压触到 warn 阈值应为 WARN");
        assertEquals(QualityOutboxMetricsCollector.WARN,
                QualityOutboxMetricsCollector.classify(1L, props.getDeadWarn(), 60L, new BigDecimal("99.90"), props),
                "出现死信应为 WARN（N-182 的 DEAD 终态正是靠这里被看见）");
        assertEquals(QualityOutboxMetricsCollector.WARN,
                QualityOutboxMetricsCollector.classify(1L, 0L, props.getOldestWarnSeconds(), new BigDecimal("99.90"), props),
                "最早未发送时长触到 warn 阈值应为 WARN");
        assertEquals(QualityOutboxMetricsCollector.CRITICAL,
                QualityOutboxMetricsCollector.classify(props.getBacklogCritical(), 0L, 0L, null, props));
        assertEquals(QualityOutboxMetricsCollector.CRITICAL,
                QualityOutboxMetricsCollector.classify(1L, props.getDeadCritical(), 0L, new BigDecimal("99.90"), props));
        assertEquals(QualityOutboxMetricsCollector.CRITICAL,
                QualityOutboxMetricsCollector.classify(1L, 0L, 0L, new BigDecimal("80.00"), props),
                "成功率低于 critical 阈值应为 CRITICAL");
        assertEquals(QualityOutboxMetricsCollector.WARN,
                QualityOutboxMetricsCollector.classify(1L, 0L, 0L, new BigDecimal("95.00"), props));
    }

    /** 幂等冲突必须可数：否则「重复投递被静默忽略」与「一条都没冲突」在指标上完全一样。 */
    @Test
    void duplicateEnqueueIncrementsTheIdempotentConflictCounter() throws Exception
    {
        IntegrationOutboxMapper mapper = mock(IntegrationOutboxMapper.class);
        when(mapper.insert(any(IntegrationOutbox.class)))
                .thenThrow(new DuplicateKeyException("Duplicate entry for key event_key"))
                .thenReturn(1);
        QualityOutboxServiceImpl service = new QualityOutboxServiceImpl();
        setField(service, "outboxMapper", mapper);

        service.enqueue("QMS:INSPECTION_RESULT:1", "INSPECTION_RESULT", "INSPECTION", 1L, "{}");
        service.enqueue("QMS:INSPECTION_RESULT:1", "INSPECTION_RESULT", "INSPECTION", 1L, "{}");
        service.enqueue("QMS:INSPECTION_RESULT:2", "INSPECTION_RESULT", "INSPECTION", 2L, "{}");

        assertEquals(1L, service.getIdempotentConflictCount(), "只有唯一索引兜底的重复入队应计 1 次");
    }

    @Test
    void alertThresholdsComeFromConfigurationWithUsableDefaults()
    {
        QualityOutboxAlertProperties props = new QualityOutboxAlertProperties();

        assertTrue(props.getBacklogWarn() > 0 && props.getBacklogCritical() > props.getBacklogWarn(),
                "积压阈值必须递增且缺配置可用: " + props.getBacklogWarn() + "/" + props.getBacklogCritical());
        assertTrue(props.getDeadWarn() > 0 && props.getDeadCritical() >= props.getDeadWarn(),
                "死信阈值必须递增且缺配置可用: " + props.getDeadWarn() + "/" + props.getDeadCritical());
        assertTrue(props.getOldestWarnSeconds() > 0 && props.getOldestCriticalSeconds() > props.getOldestWarnSeconds(),
                "时长阈值必须递增且缺配置可用: " + props.getOldestWarnSeconds() + "/" + props.getOldestCriticalSeconds());
        assertTrue(props.getSuccessRateWarnPercent().compareTo(props.getSuccessRateCriticalPercent()) > 0,
                "成功率阈值是「低于即报警」，warn 必须高于 critical");
        assertTrue(props.getSampleWindowHours() > 0, "成功率窗口必须为正: " + props.getSampleWindowHours());
    }

    /** Connector/J 8 把 Map 结果里的 DATETIME 取成 LocalDateTime，只认 java.util.Date 会静默丢样。 */
    @Test
    void oldestUnconsumedSecondsToleratesLocalDateTimeFromDriver() throws Exception
    {
        Date dbNow = Date.from(java.time.Instant.parse("2026-12-24T10:00:00Z"));
        IntegrationOutboxMapper mapper = mock(IntegrationOutboxMapper.class);
        when(mapper.selectStatusSummary(anyString(), any(Date.class))).thenReturn(List.of(
                row("PENDING", 2L, 2L, 0L, Timestamp.from(dbNow.toInstant().minus(Duration.ofMinutes(9))),
                        LocalDateTime.ofInstant(dbNow.toInstant().minus(Duration.ofMinutes(30)), ZoneId.systemDefault()))));
        when(mapper.selectDatabaseTime()).thenReturn(dbNow);

        OutboxBacklogMetrics metrics = collectorWith(mapper, conflictingService(0)).collect();

        assertEquals(1800L, metrics.getOldestUnconsumedSeconds(),
                "oldestUnconsumedAt 以 LocalDateTime 返回时必须照样算出滞留秒数");
    }

    // ---------- 夹具 ----------

    private static Map<String, Object> row(String status, Long total, Long windowed, Long retries, Timestamp oldest)
    {
        return row(status, total, windowed, retries, oldest, null);
    }

    private static Map<String, Object> row(String status, Long total, Long windowed, Long retries, Timestamp oldest,
            LocalDateTime oldestAsLocal)
    {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("publishStatus", status);
        map.put("eventCount", total);
        map.put("windowEvents", windowed);
        map.put("retryTotal", retries == null ? null : new BigDecimal(retries));
        map.put("oldestUnconsumedAt", oldestAsLocal != null ? oldestAsLocal : oldest);
        return map;
    }

    private static QualityOutboxMetricsCollector collectorWith(IntegrationOutboxMapper mapper,
            IQualityOutboxService service) throws Exception
    {
        QualityOutboxMetricsCollector collector = new QualityOutboxMetricsCollector();
        setField(collector, "outboxMapper", mapper);
        setField(collector, "qualityOutboxService", service);
        setField(collector, "alertProperties", new QualityOutboxAlertProperties());
        return collector;
    }

    private static IQualityOutboxService conflictingService(long conflicts)
    {
        return new QualityOutboxServiceImpl()
        {
            @Override
            public long getIdempotentConflictCount()
            {
                return conflicts;
            }
        };
    }

    private static void setField(Object target, String name, Object value) throws Exception
    {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static String compactSqlOf(String methodName)
    {
        for (Method m : IntegrationOutboxMapper.class.getMethods())
        {
            if (!m.getName().equals(methodName))
            {
                continue;
            }
            Select select = m.getAnnotation(Select.class);
            assertNotNull(select, methodName + " 缺 @Select 注解");
            return String.join(" ", select.value()).replaceAll("\\s+", " ");
        }
        throw new AssertionError("IntegrationOutboxMapper 没有方法 " + methodName);
    }
}
