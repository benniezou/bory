package com.bory.dataproc.outbound.service;

import java.time.Duration;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicLong;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.bory.dataproc.outbound.config.OutboundProperties;

/**
 * 死信告警聚合器：先聚合、后发送。
 *
 * <p>上一版在失败分支里直接起裸线程发一条消息，三个问题：
 * <ol>
 *   <li><b>告警风暴</b>：一个对端挂掉，5 分钟能产上万条 DEAD_LETTER，机器人每分钟限 20 条，
 *       第 21 条起全丢 —— 等于没告警，还顺手把自己封了；</li>
 *   <li><b>裸线程无兜底</b>：发送异常无人接，告警静默丢失，日志里连痕迹都没有；</li>
 *   <li><b>状态词表错</b>：终态是 DEAD_LETTER / FAILED_PERMANENT，没有 FAILED，if 永远不成立。</li>
 * </ol>
 * 这里按 (租户, host, 结局) 在窗口内只发一条汇总，单条带样本 taskId，并叠加
 * 「每分钟总条数」与「同时在途条数」两道闸。窗口参数来自 {@code bory.outbound.alert.*}（P-07 单一口径）。
 *
 * @author bory
 */
@Component
public class DeadLetterAlerter
{
    private static final Logger log = LoggerFactory.getLogger(DeadLetterAlerter.class);

    /** 聚合窗口容量上限：防止大量不同 tenant|host|outcome 键把内存撑爆 */
    public static final int MAX_WINDOWS = 1024;

    private final OutboundProperties props;

    /** key = tenant|host|outcome -> 窗口状态；容量有界，溢出时优先驱逐空闲已归零窗口 */
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    /** 保护窗口插入/驱逐与窗口计数初始化，发送本身不持有该锁 */
    private final Object windowLock = new Object();

    private final AtomicLong minuteStart = new AtomicLong(0L);
    private final AtomicLong sentThisMinute = new AtomicLong(0L);

    private final Semaphore inFlight;

    /** 累计发出的告警条数（测试与巡检用，不是业务指标） */
    private final AtomicLong sentTotal = new AtomicLong(0L);
    /** 因限流被丢弃的次数 —— 这个数字本身就该被看见，否则「没告警」和「告警没发出去」分不清 */
    private final AtomicLong throttledTotal = new AtomicLong(0L);

    private volatile AlertChannel channel;

    public DeadLetterAlerter(OutboundProperties props)
    {
        this.props = props;
        this.inFlight = new Semaphore(Math.max(1, props.getAlert().getInFlightCap()));
        this.channel = (title, markdown) -> log.error("[外呼死信告警] {}\n{}", title, markdown);
    }

    /** 告警出口。生产接企业微信/钉钉/站内信；默认只写日志，绝不静默 */
    public interface AlertChannel
    {
        void send(String title, String markdown) throws Exception;
    }

    /** 允许业务侧注入真实通道；传 null 保持默认（日志） */
    public void setChannel(AlertChannel channel)
    {
        if (channel != null)
        {
            this.channel = channel;
        }
    }

    /**
     * 任务落入 DEAD_LETTER 时由门面调用。本方法不做任何阻塞 IO 之外的事情，
     * 通道异常一律就地吞掉并记日志 —— 告警失败绝不能把外呼主流程带下水。
     */
    public void onDeadLetter(String tenantId, String taskId, String host, String outcome, String errorCode)
    {
        String key = (tenantId == null ? "-" : tenantId) + "|" + (host == null ? "-" : host)
                + "|" + (outcome == null ? "UNKNOWN" : outcome);
        long now = System.currentTimeMillis();
        Window w;
        long count;
        synchronized (windowLock)
        {
            w = windows.get(key);
            if (w == null)
            {
                if (windows.size() >= MAX_WINDOWS)
                {
                    evictForCapacityLocked(now);
                }
                w = new Window();
                windows.put(key, w);
            }
            w.lastTouchedAt = now;
            count = w.count.incrementAndGet();
            w.sample = taskId;
        }

        boolean shouldSend;
        synchronized (w)
        {
            shouldSend = now - w.lastSentAt >= windowMillis();
            if (shouldSend)
            {
                w.lastSentAt = now;
            }
        }
        if (!shouldSend)
        {
            // 窗口内静默：计数继续累加，等下一条汇总带出去
            return;
        }
        if (!allowSend())
        {
            throttledTotal.incrementAndGet();
            log.warn("告警被每分钟上限拦截: key={} 累计={}", key, count);
            return;
        }
        if (!inFlight.tryAcquire())
        {
            throttledTotal.incrementAndGet();
            log.warn("告警被在途上限丢弃: key={}", key);
            return;
        }
        try
        {
            channel.send("外呼死信告警：" + host + " / " + outcome,
                    "- 租户：`" + tenantId + "`\n- 目标：`" + host + "`\n- 结局：`" + outcome
                            + "`（错误码 `" + (errorCode == null ? "-" : errorCode) + "`）\n- 窗口内累计：**"
                            + count + "** 条\n- 样本 taskId：`" + (taskId == null ? "-" : taskId) + "`\n"
                            + "- 建议：先看该 host 近 5 分钟的 5xx/超时占比，判断是对端故障还是本地配置问题；"
                            + "确认对端未收到后再重推。");
            sentTotal.incrementAndGet();
            w.count.set(0L);
            w.lastTouchedAt = System.currentTimeMillis();
        }
        catch (Exception e)
        {
            // 通道失败必须留痕，否则「告警失败」这件事本身无人知晓
            log.error("死信告警通道失败: key={} 累计={}", key, count, e);
        }
        finally
        {
            inFlight.release();
        }
    }

    /** 周期补发：把窗口内被静默掉的量再汇总一条，避免低频但持续的失败被吞掉 */
    public void flushDigest()
    {
        long now = System.currentTimeMillis();
        cleanupIdleWindows(now);
        for (Map.Entry<String, Window> e : windows.entrySet())
        {
            Window w = e.getValue();
            long pending = w.count.get();
            if (pending <= 0L)
            {
                continue;
            }
            synchronized (w)
            {
                // 汇总仍遵守聚合窗口，避免 30s/1min 的调度入口把 5min 窗口拆成告警风暴
                if (now - w.lastSentAt < windowMillis())
                {
                    continue;
                }
                w.lastSentAt = now;
            }
            if (!allowSend() || !inFlight.tryAcquire())
            {
                throttledTotal.incrementAndGet();
                continue;
            }
            try
            {
                channel.send("外呼失败累计：" + e.getKey(),
                        "- 窗口内累计 **" + pending + "** 条（已按窗口合并）\n- 样本 taskId：`" + w.sample + "`");
                sentTotal.incrementAndGet();
                // 发送期间可能又累加了新失败，按本次已发数量扣减而不是直接清零
                w.count.addAndGet(-pending);
                if (w.count.get() <= 0L)
                {
                    w.lastTouchedAt = System.currentTimeMillis();
                }
            }
            catch (Exception ex)
            {
                log.error("汇总告警通道失败: key={}", e.getKey(), ex);
            }
            finally
            {
                inFlight.release();
            }
        }
        // 汇总后归零且空闲的窗口及时释放，避免长时间运行后窗口 map 只增不减
        cleanupIdleWindows(System.currentTimeMillis());
    }

    /** 仅在容量满时调用：优先驱逐空闲且已归零的窗口，其次归零窗口，最后最久未触达窗口 */
    private void evictForCapacityLocked(long now)
    {
        long idleMillis = Math.max(windowMillis(), 0L);
        String idleZeroKey = null;
        long idleZeroOldest = Long.MAX_VALUE;
        String zeroKey = null;
        long zeroOldest = Long.MAX_VALUE;
        String oldestKey = null;
        long oldest = Long.MAX_VALUE;
        for (Map.Entry<String, Window> e : windows.entrySet())
        {
            Window w = e.getValue();
            long touched = w.lastTouchedAt;
            if (w.count.get() <= 0L)
            {
                if (now - touched >= idleMillis && touched < idleZeroOldest)
                {
                    idleZeroOldest = touched;
                    idleZeroKey = e.getKey();
                }
                if (touched < zeroOldest)
                {
                    zeroOldest = touched;
                    zeroKey = e.getKey();
                }
            }
            if (touched < oldest)
            {
                oldest = touched;
                oldestKey = e.getKey();
            }
        }
        String victim = idleZeroKey != null ? idleZeroKey : (zeroKey != null ? zeroKey : oldestKey);
        if (victim == null)
        {
            return;
        }
        Window removed = windows.remove(victim);
        if (removed != null && removed.count.get() > 0L)
        {
            log.warn("死信告警窗口达到上限 {}，驱逐仍有未发计数的窗口: key={} pending={}", MAX_WINDOWS, victim,
                    removed.count.get());
        }
    }

    /** 清理已归零且空闲超过聚合窗口的条目；仍有未发计数的窗口不动，避免丢告警 */
    private void cleanupIdleWindows(long now)
    {
        long idleMillis = Math.max(windowMillis(), 0L);
        synchronized (windowLock)
        {
            Iterator<Map.Entry<String, Window>> it = windows.entrySet().iterator();
            while (it.hasNext())
            {
                Window w = it.next().getValue();
                if (w.count.get() <= 0L && now - w.lastTouchedAt >= idleMillis)
                {
                    it.remove();
                }
            }
        }
    }

    private boolean allowSend()
    {
        long now = System.currentTimeMillis();
        long start = minuteStart.get();
        if (now - start >= 60_000L && minuteStart.compareAndSet(start, now))
        {
            sentThisMinute.set(0L);
        }
        return sentThisMinute.incrementAndGet() <= Math.max(1, props.getAlert().getMaxPerMinute());
    }

    private long windowMillis()
    {
        Duration w = props.getAlert().getWindow();
        return w == null ? Duration.ofMinutes(5).toMillis() : Math.max(0L, w.toMillis());
    }

    /** 当前活跃窗口数（巡检用，也用于自证聚合确实生效） */
    public int windowCount()
    {
        return windows.size();
    }

    public long sentTotal()
    {
        return sentTotal.get();
    }

    public long throttledTotal()
    {
        return throttledTotal.get();
    }

    /** 测试用：清空聚合状态 */
    public void reset()
    {
        synchronized (windowLock)
        {
            windows.clear();
        }
        sentThisMinute.set(0L);
        minuteStart.set(0L);
    }

    private static final class Window
    {
        final AtomicLong count = new AtomicLong(0L);
        volatile long lastSentAt;
        volatile long lastTouchedAt;
        volatile String sample;
    }
}
