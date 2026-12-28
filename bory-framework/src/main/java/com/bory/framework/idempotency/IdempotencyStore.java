package com.bory.framework.idempotency;

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 业务幂等状态存储：进程内 TTL Map 作为一级缓存与数据库故障兜底，可选持久化到
 * {@code erp_idempotency_record} 以支持单机重启后的完成态回放、请求摘要校验、租约接管与分批清理。
 *
 * <p>无持久化仓储时保持纯内存状态机；注入 {@link IdempotencyRepository} 后写操作以数据库条件更新为准，
 * 仓储异常只记告警并降级到进程内状态，不阻断业务请求。</p>
 *
 * @author bory
 */
@Component
public class IdempotencyStore
{
    private static final Logger log = LoggerFactory.getLogger(IdempotencyStore.class);

    /** 在途处理租约 TTL：需覆盖一次写请求的正常处理上限（前端超时 60s），避免处理中提前过期 */
    public static final Duration LOCK_TTL = Duration.ofSeconds(120);

    /** 成功/失败结果留存 TTL：覆盖前端超时重试与弱网补发窗口 */
    public static final Duration RESULT_TTL = Duration.ofDays(7);

    public static final int CLEANUP_BATCH_SIZE = 1000;

    private static final int SWEEP_INTERVAL = 256;

    private static final int MAX_CLEANUP_BATCHES = 100;

    private static final int RESPONSE_SUMMARY_MAX_LENGTH = 512;

    private final ConcurrentHashMap<String, Entry> entries = new ConcurrentHashMap<>();

    private final LongSupplier nowMillis;

    private final IdempotencyRepository repository;

    private final AtomicLong writes = new AtomicLong();

    public IdempotencyStore()
    {
        this(System::currentTimeMillis, null);
    }

    @Autowired
    public IdempotencyStore(IdempotencyRepository repository)
    {
        this(System::currentTimeMillis, repository);
    }

    IdempotencyStore(LongSupplier nowMillis)
    {
        this(nowMillis, null);
    }

    IdempotencyStore(LongSupplier nowMillis, IdempotencyRepository repository)
    {
        this.nowMillis = nowMillis;
        this.repository = repository;
    }

    public IdempotencyRecord read(String stateKey)
    {
        if (stateKey == null)
        {
            return null;
        }
        long now = nowMillis.getAsLong();
        Entry entry = entries.get(stateKey);
        if (entry != null)
        {
            if (!entry.isExpired(now))
            {
                return entry.record();
            }
            entries.remove(stateKey, entry);
        }
        if (repository == null)
        {
            return null;
        }
        try
        {
            return repository.findActive(stateKey, now);
        }
        catch (Exception e)
        {
            log.warn("读取持久化幂等状态失败，降级为进程内状态: stateKey={}", stateKey, e);
            return null;
        }
    }

    public boolean tryStart(String stateKey, IdempotencyRecord record, Duration ttl)
    {
        return tryStart(stateKey, record, ttl, ttl);
    }

    public boolean tryStart(String stateKey, IdempotencyRecord record, Duration leaseTtl, Duration retentionTtl)
    {
        if (stateKey == null || record == null || !isPositive(leaseTtl) || !isPositive(retentionTtl))
        {
            return false;
        }
        long now = nowMillis.getAsLong();
        long lockedUntil = now + leaseTtl.toMillis();
        long expiresAt = now + retentionTtl.toMillis();
        IdempotencyRecord scheduled = record.scheduledAt(lockedUntil, expiresAt, now);
        if (repository != null)
        {
            try
            {
                if (!repository.tryStart(stateKey, scheduled, now))
                {
                    return false;
                }
                entries.put(stateKey, new Entry(scheduled, expiresAt));
                maybeSweep(now);
                return true;
            }
            catch (Exception e)
            {
                log.warn("持久化幂等抢占失败，降级为进程内抢占: stateKey={}", stateKey, e);
            }
        }
        boolean acquired = tryStartLocal(stateKey, scheduled, now);
        if (acquired)
        {
            maybeSweep(now);
        }
        return acquired;
    }

    public boolean markCompleted(String stateKey, String token, int httpStatus, String responseJson, Duration ttl)
    {
        String code = String.valueOf(httpStatus);
        String summary = responseJson != null && responseJson.length() > RESPONSE_SUMMARY_MAX_LENGTH
                ? responseJson.substring(0, RESPONSE_SUMMARY_MAX_LENGTH) : responseJson;
        return markCompleted(stateKey, token, httpStatus, code, summary, responseJson, ttl);
    }

    public boolean markCompleted(String stateKey, String token, int httpStatus, String responseCode,
            String responseSummary, String responseJson, Duration ttl)
    {
        if (stateKey == null || token == null || !isPositive(ttl))
        {
            return false;
        }
        long now = nowMillis.getAsLong();
        long expiresAt = now + ttl.toMillis();
        IdempotencyRecord completed = IdempotencyRecord.completed(token, "", httpStatus, responseJson, now)
                .completedAt(now, expiresAt, httpStatus, responseCode, responseSummary, responseJson);
        if (repository != null)
        {
            try
            {
                boolean updated = repository.markCompleted(stateKey, token, completed, now);
                if (updated)
                {
                    mirrorCompleted(stateKey, token, completed, now);
                    maybeSweep(now);
                }
                return updated;
            }
            catch (Exception e)
            {
                log.warn("持久化幂等完成态回写失败，降级为进程内回写: stateKey={}", stateKey, e);
            }
        }
        boolean updated = markCompletedLocal(stateKey, token, completed, expiresAt, now);
        if (updated)
        {
            maybeSweep(now);
        }
        return updated;
    }

    public boolean releaseIfInProgress(String stateKey, String token)
    {
        if (stateKey == null || token == null)
        {
            return false;
        }
        long now = nowMillis.getAsLong();
        if (repository != null)
        {
            try
            {
                boolean released = repository.releaseIfInProgress(stateKey, token, now);
                if (released)
                {
                    removeOwnedLocal(stateKey, token, now, false);
                }
                return released;
            }
            catch (Exception e)
            {
                log.warn("持久化幂等在途态释放失败，降级为进程内释放: stateKey={}", stateKey, e);
            }
        }
        return removeOwnedLocal(stateKey, token, now, true);
    }

    private boolean tryStartLocal(String stateKey, IdempotencyRecord record, long now)
    {
        boolean[] acquired = { false };
        entries.compute(stateKey, (key, existing) -> {
            if (existing != null && !existing.isExpired(now))
            {
                IdempotencyRecord current = existing.record();
                boolean reclaimable = current.isFailed()
                        || (current.isInProgress() && current.lockedUntilEpochMs() <= now);
                if (!reclaimable || !Objects.equals(current.requestHash(), record.requestHash()))
                {
                    return existing;
                }
            }
            acquired[0] = true;
            return new Entry(record, record.expiresAtEpochMs());
        });
        return acquired[0];
    }

    private boolean markCompletedLocal(String stateKey, String token, IdempotencyRecord completed,
            long expiresAt, long now)
    {
        boolean[] updated = { false };
        entries.computeIfPresent(stateKey, (key, existing) -> {
            if (existing.isExpired(now))
            {
                return null;
            }
            IdempotencyRecord current = existing.record();
            if (!current.isInProgress() || !token.equals(current.token())
                    || current.lockedUntilEpochMs() <= now)
            {
                return existing;
            }
            updated[0] = true;
            return new Entry(current.completedAt(now, expiresAt, completed.httpStatus(),
                    completed.responseCode(), completed.responseSummary(), completed.responseJson()), expiresAt);
        });
        return updated[0];
    }

    private void mirrorCompleted(String stateKey, String token, IdempotencyRecord completed, long now)
    {
        entries.computeIfPresent(stateKey, (key, existing) -> {
            if (existing.isExpired(now))
            {
                return null;
            }
            IdempotencyRecord current = existing.record();
            if (!current.isInProgress() || !token.equals(current.token())
                    || current.lockedUntilEpochMs() <= now)
            {
                return existing;
            }
            return new Entry(current.completedAt(now, completed.expiresAtEpochMs(), completed.httpStatus(),
                    completed.responseCode(), completed.responseSummary(), completed.responseJson()),
                    completed.expiresAtEpochMs());
        });
    }

    private boolean removeOwnedLocal(String stateKey, String token, long now, boolean onlyOwned)
    {
        boolean[] removed = { false };
        entries.computeIfPresent(stateKey, (key, existing) -> {
            if (existing.isExpired(now))
            {
                removed[0] = !onlyOwned;
                return null;
            }
            IdempotencyRecord current = existing.record();
            if (!current.isInProgress() || !token.equals(current.token())
                    || current.lockedUntilEpochMs() <= now)
            {
                return existing;
            }
            removed[0] = true;
            return null;
        });
        return removed[0];
    }

    /**
     * 回收超时租约并按 1000 行分批删除过期终态记录，同时清理进程内对应条目；返回处理条数。
     */
    public int cleanupExpired()
    {
        return cleanupExpired(nowMillis.getAsLong());
    }

    private int cleanupExpired(long now)
    {
        int removedLocal = 0;
        for (String key : entries.keySet())
        {
            Entry entry = entries.get(key);
            if (entry != null && entry.isStale(now) && entries.remove(key, entry))
            {
                removedLocal++;
            }
        }
        if (repository == null)
        {
            return removedLocal;
        }
        try
        {
            int reclaimed = Math.max(0, repository.reclaimExpiredLeases(now));
            int deleted = 0;
            int batches = 0;
            int batch;
            do
            {
                batch = Math.max(0, repository.deleteExpiredTerminal(now, CLEANUP_BATCH_SIZE));
                deleted += batch;
                batches++;
            }
            while (batch >= CLEANUP_BATCH_SIZE && batches < MAX_CLEANUP_BATCHES);
            return Math.max(removedLocal, reclaimed + deleted);
        }
        catch (Exception e)
        {
            log.warn("清理过期持久化幂等记录失败，已清理进程内条目数={}: now={}", removedLocal, now, e);
            return removedLocal;
        }
    }

    private void maybeSweep(long now)
    {
        if ((writes.incrementAndGet() % SWEEP_INTERVAL) != 0)
        {
            return;
        }
        cleanupExpired(now);
    }

    private static boolean isPositive(Duration duration)
    {
        return duration != null && !duration.isZero() && !duration.isNegative();
    }

    private record Entry(IdempotencyRecord record, long expiresAtMillis)
    {
        boolean isExpired(long now)
        {
            return expiresAtMillis <= now;
        }

        boolean isStale(long now)
        {
            IdempotencyRecord current = record;
            return isExpired(now)
                    || (current.isInProgress() && current.lockedUntilEpochMs() <= now);
        }
    }
}
