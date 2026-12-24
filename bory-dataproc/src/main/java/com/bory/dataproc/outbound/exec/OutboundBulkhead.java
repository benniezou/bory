package com.bory.dataproc.outbound.exec;

import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.support.BoundedTtlCache;

import java.util.concurrent.Semaphore;

/**
 * 双层舱壁：全局在途 + 单 host 在途，两层都「拿不到就立即拒」，不排队。
 *
 * <p>排队只是把延迟转嫁给上游，而且排队期间租约照样在流失；被拒的任务由调度层
 * 退还队列并<b>退回 attempt_no</b>（本地限流不是对端的错）。
 *
 * <p>per-host 许可表必须有界并带过期（见 {@link BoundedTtlCache}）：host 由调用方决定。
 *
 * @author bory
 */
public class OutboundBulkhead
{
    private final Semaphore global;
    private final BoundedTtlCache<String, Semaphore> perHost;
    private final int perHostPermits;

    public OutboundBulkhead(OutboundProperties.Bulkhead bulkhead)
    {
        this.perHostPermits = Math.max(1, bulkhead.getPerHostPermits());
        this.global = new Semaphore(Math.max(1, bulkhead.getGlobalPermits()));
        this.perHost = new BoundedTtlCache<>(Math.max(1, bulkhead.getHostCacheMaxSize()), bulkhead.getHostCacheExpire());
    }

    /** 先抢全局再抢 host；任何一步失败都必须把已拿到的放回，否则许可单向漏光 */
    public boolean tryAcquire(String host)
    {
        if (!global.tryAcquire())
        {
            return false;
        }
        Semaphore hostPermits = perHost.get(hostKey(host),
                k -> new Semaphore(perHostPermits));
        if (!hostPermits.tryAcquire())
        {
            global.release();
            return false;
        }
        return true;
    }

    public void release(String host)
    {
        Semaphore hostPermits = perHost.getIfPresent(hostKey(host));
        if (hostPermits != null)
        {
            hostPermits.release();
        }
        global.release();
    }

    public int availableGlobal()
    {
        return global.availablePermits();
    }

    public int availableHost(String host)
    {
        Semaphore s = perHost.getIfPresent(hostKey(host));
        return s == null ? perHostPermits : s.availablePermits();
    }

    /** 舱壁表当前条目数，给「表必须有界」的自检用例用 */
    public int hostTableSize()
    {
        return perHost.size();
    }

    private static String hostKey(String host)
    {
        return host == null ? "unknown" : host.toLowerCase();
    }
}
