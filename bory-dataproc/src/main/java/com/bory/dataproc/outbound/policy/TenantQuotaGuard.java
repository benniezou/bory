package com.bory.dataproc.outbound.policy;

import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.support.BoundedTtlCache;

import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 租户级配额闸门。没有它，同步端点就是一个「带鉴权的出口代理」。
 *
 * <p>两类配额分开算，因为出错方式不同：
 * <ul>
 *   <li><b>在途并发</b>：同步端点用，许可必须在 finally 里释放；</li>
 *   <li><b>待执行任务数</b>：异步投递用，任务落到终态才减，建单完成就减等于没配额。</li>
 * </ul>
 * 两个容器都有界（见 {@link BoundedTtlCache}）：租户键可枚举时 Map 会慢慢撑爆。
 *
 * @author bory
 */
public class TenantQuotaGuard
{
    private final OutboundProperties props;
    private final BoundedTtlCache<String, Semaphore> concurrency;
    private final BoundedTtlCache<String, AtomicInteger> pending;

    public TenantQuotaGuard(OutboundProperties props)
    {
        this.props = props;
        this.concurrency = new BoundedTtlCache<>(20_000, java.time.Duration.ofHours(1));
        this.pending = new BoundedTtlCache<>(20_000, java.time.Duration.ofHours(1));
    }

    /** 同步端点：占用一个在途许可，拿不到立即返回 false（排队只是把延迟转嫁给上游） */
    public boolean tryAcquire(String tenantId)
    {
        Semaphore s = concurrency.get(tenantId, k -> new Semaphore(Math.max(1, props.getQuota().getConcurrencyPerTenant())));
        return s.tryAcquire();
    }

    /** 必须在 finally 里调用；少一次 release 该租户就永久少一个许可 */
    public void release(String tenantId)
    {
        Semaphore s = concurrency.getIfPresent(tenantId);
        if (s != null)
        {
            s.release();
        }
    }

    /** 当前可用在途许可：只给自检用例断言「超时后没有漏放」用 */
    public int availableOf(String tenantId)
    {
        Semaphore s = concurrency.getIfPresent(tenantId);
        return s == null ? props.getQuota().getConcurrencyPerTenant() : s.availablePermits();
    }

    /** 异步投递：占用一个待执行名额 */
    public boolean tryAcquireSubmit(String tenantId)
    {
        AtomicInteger c = pending.get(tenantId, k -> new AtomicInteger());
        int limit = Math.max(1, props.getQuota().getPendingPerTenant());
        while (true)
        {
            int cur = c.get();
            if (cur >= limit)
            {
                return false;
            }
            if (c.compareAndSet(cur, cur + 1))
            {
                return true;
            }
        }
    }

    /** 任务落到终态时调用 */
    public void releaseSubmit(String tenantId)
    {
        AtomicInteger c = pending.getIfPresent(tenantId);
        if (c == null)
        {
            return;
        }
        while (true)
        {
            int cur = c.get();
            if (cur <= 0)
            {
                return;
            }
            if (c.compareAndSet(cur, cur - 1))
            {
                return;
            }
        }
    }

    public int pendingOf(String tenantId)
    {
        AtomicInteger c = pending.getIfPresent(tenantId);
        return c == null ? 0 : c.get();
    }
}
