package com.bory.dataproc.outbound.exec;

import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.support.BoundedTtlCache;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Semaphore;

/**
 * 双层舱壁：全局在途 + 单 host 在途，两层都「拿不到就立即拒」，不排队。
 *
 * <p>排队只是把延迟转嫁给上游，而且排队期间租约照样在流失；被拒的任务由调度层
 * 退还队列并<b>退回 attempt_no</b>（本地限流不是对端的错）。
 *
 * <p>per-host 许可表必须有界并带过期（见 {@link BoundedTtlCache}）：host 由调用方决定。
 * 在途 gate 另外记入 active：TTL 驱逐只清空闲项，在途请求归还时仍能找到同一信号量，
 * 不会被重建出的满额 gate 覆盖导致同 host 超限。
 *
 * @author bory
 */
public class OutboundBulkhead
{
    private static final class HostGate
    {
        final Semaphore permits;
        int inFlight;

        HostGate(int permits)
        {
            this.permits = new Semaphore(permits);
        }
    }

    private final Semaphore global;
    private final BoundedTtlCache<String, HostGate> perHost;
    private final int perHostPermits;
    private final Map<String, HostGate> active = new HashMap<>();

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
        String key = hostKey(host);
        synchronized (this)
        {
            HostGate gate = active.get(key);
            if (gate == null)
            {
                gate = perHost.get(key, k -> new HostGate(perHostPermits));
            }
            if (!gate.permits.tryAcquire())
            {
                global.release();
                return false;
            }
            gate.inFlight++;
            active.put(key, gate);
            return true;
        }
    }

    public void release(String host)
    {
        String key = hostKey(host);
        synchronized (this)
        {
            HostGate gate = active.get(key);
            if (gate != null)
            {
                gate.permits.release();
                if (--gate.inFlight <= 0)
                {
                    active.remove(key, gate);
                }
            }
            else
            {
                HostGate cached = perHost.getIfPresent(key);
                if (cached != null)
                {
                    cached.permits.release();
                }
            }
        }
        global.release();
    }

    public int availableGlobal()
    {
        return global.availablePermits();
    }

    public int availableHost(String host)
    {
        String key = hostKey(host);
        synchronized (this)
        {
            HostGate gate = active.get(key);
            if (gate == null)
            {
                gate = perHost.getIfPresent(key);
            }
            return gate == null ? perHostPermits : gate.permits.availablePermits();
        }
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
