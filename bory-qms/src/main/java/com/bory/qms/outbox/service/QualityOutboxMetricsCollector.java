package com.bory.qms.outbox.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.bory.qms.outbox.config.QualityOutboxAlertProperties;
import com.bory.qms.outbox.domain.OutboxBacklogMetrics;
import com.bory.qms.outbox.mapper.IntegrationOutboxMapper;

/**
 * 发件箱积压指标采集（N-183）。
 *
 * <p>补齐 BE-24 §8 要求的七个指标与三档判定：此前发件箱没有任何查询出口，
 * 唯一可见性是 ERP 消费者失败时的一行 {@code log.warn}，DEAD 终态（N-182）落地后
 * 依旧没人能看见死信。指标只读、不改动任何事件状态。
 *
 * <p>口径：积压量（pending/failed/dead）是瞬时水位，取全量当前状态；成功率只在
 * {@code sampleWindowHours} 窗口内的终态事件上计算，窗口内没有终态时返回 {@code null}
 * 而不是 100%——「没数据」不能报成「全成功」。
 *
 * @author bory
 * @date 2026-12-24
 */
@Service
public class QualityOutboxMetricsCollector
{
    public static final String NORMAL = "NORMAL";

    public static final String WARN = "WARN";

    public static final String CRITICAL = "CRITICAL";

    @Autowired
    private IntegrationOutboxMapper outboxMapper;

    @Autowired
    private IQualityOutboxService qualityOutboxService;

    @Autowired
    private QualityOutboxAlertProperties alertProperties;

    public OutboxBacklogMetrics collect()
    {
        Date sampledAt = outboxMapper.selectDatabaseTime();
        int windowHours = alertProperties.getSampleWindowHours();
        Date since = new Date(sampledAt.getTime() - windowHours * 60_000L * 60L);
        List<Map<String, Object>> rows = outboxMapper.selectStatusSummary(IQualityOutboxService.TARGET_SYSTEM, since);

        long pending = 0L;
        long processing = 0L;
        long failed = 0L;
        long dead = 0L;
        long success = 0L;
        long retryTotal = 0L;
        long successWindow = 0L;
        long terminalWindow = 0L;
        Date oldestUnconsumedAt = null;

        for (Map<String, Object> row : rows)
        {
            String status = String.valueOf(row.get("publishStatus"));
            long total = longOf(row.get("eventCount"));
            long windowed = longOf(row.get("windowEvents"));
            retryTotal += longOf(row.get("retryTotal"));
            Date rowOldest = dateOf(row.get("oldestUnconsumedAt"));
            if (rowOldest != null && (oldestUnconsumedAt == null || rowOldest.before(oldestUnconsumedAt)))
            {
                oldestUnconsumedAt = rowOldest;
            }
            switch (status)
            {
                case "PENDING" -> pending += total;
                case "PROCESSING" -> processing += total;
                case "FAILED" -> {
                    failed += total;
                    terminalWindow += windowed;
                }
                case "DEAD" -> {
                    dead += total;
                    terminalWindow += windowed;
                }
                case "SUCCESS" -> {
                    success += total;
                    successWindow += windowed;
                    terminalWindow += windowed;
                }
                default -> throw new IllegalStateException("发件箱出现未知 publish_status：" + status);
            }
        }

        OutboxBacklogMetrics metrics = new OutboxBacklogMetrics();
        metrics.setPending(pending);
        metrics.setProcessing(processing);
        metrics.setFailed(failed);
        metrics.setDead(dead);
        metrics.setSuccess(success);
        metrics.setRetryTotal(retryTotal);
        metrics.setOldestUnconsumedSeconds(oldestUnconsumedAt == null ? null
                : Math.max(0L, (sampledAt.getTime() - oldestUnconsumedAt.getTime()) / 1000L));
        metrics.setSuccessRatePercent(terminalWindow == 0L ? null
                : BigDecimal.valueOf(successWindow * 100L)
                        .divide(BigDecimal.valueOf(terminalWindow), 2, RoundingMode.HALF_UP));
        metrics.setIdempotentConflictCount(qualityOutboxService.getIdempotentConflictCount());
        metrics.setSampleWindowHours(windowHours);
        metrics.setSampledAt(sampledAt);
        metrics.setLevel(classify(pending, dead, metrics.getOldestUnconsumedSeconds(),
                metrics.getSuccessRatePercent(), alertProperties));
        return metrics;
    }

    /** §8 三档：四项判据取最严一档——积压量、死信量、最早未发送时长是「达到即报」，成功率是「低于即报」。 */
    public static String classify(long pending, long dead, Long oldestUnconsumedSeconds,
            BigDecimal successRatePercent, QualityOutboxAlertProperties props)
    {
        if (pending >= props.getBacklogCritical() || dead >= props.getDeadCritical()
                || exceeds(oldestUnconsumedSeconds, props.getOldestCriticalSeconds())
                || below(successRatePercent, props.getSuccessRateCriticalPercent()))
        {
            return CRITICAL;
        }
        if (pending >= props.getBacklogWarn() || dead >= props.getDeadWarn()
                || exceeds(oldestUnconsumedSeconds, props.getOldestWarnSeconds())
                || below(successRatePercent, props.getSuccessRateWarnPercent()))
        {
            return WARN;
        }
        return NORMAL;
    }

    private static boolean exceeds(Long value, long threshold)
    {
        return value != null && value >= threshold;
    }

    private static boolean below(BigDecimal value, BigDecimal threshold)
    {
        return value != null && value.compareTo(threshold) < 0;
    }

    /** Map 结果集里 DATETIME 可能是 Timestamp，也可能是 Connector/J 8 默认的 LocalDateTime。 */
    private static Date dateOf(Object value)
    {
        if (value instanceof Date date)
        {
            return date;
        }
        if (value instanceof LocalDateTime localDateTime)
        {
            return Date.from(localDateTime.atZone(ZoneId.systemDefault()).toInstant());
        }
        return null;
    }

    /** COUNT(*) 返 Long、SUM() 返 BigDecimal，统一按整型取。 */
    private static long longOf(Object value)
    {
        return value instanceof Number number ? number.longValue() : 0L;
    }
}
