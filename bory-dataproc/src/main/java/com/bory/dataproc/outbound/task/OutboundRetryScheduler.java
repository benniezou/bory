package com.bory.dataproc.outbound.task;

import java.time.Duration;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.domain.OutboundOutcome;
import com.bory.dataproc.outbound.domain.OutboundResult;
import com.bory.dataproc.outbound.service.ApiOutboundFacade;
import com.bory.dataproc.outbound.service.OutboxRelay;
import com.bory.dataproc.outbound.service.RetentionCleaner;

/**
 * 到期任务领取与派发（P-06 修正后的 MySQL 三段式）。
 *
 * <p>原实现是 PostgreSQL 专属 SQL（{@code make_interval} / {@code INSERT ... RETURNING} /
 * {@code UPDATE ... FROM}），MySQL 9.7 直接语法报错。改成三段：
 * <ol>
 *   <li><b>候选 SELECT</b>：{@code status IN ('PENDING','RETRY_WAIT') AND next_retry_time <= NOW(3)}，
 *       <b>不加</b> {@code FOR UPDATE SKIP LOCKED} —— 候选集只是建议，不是所有权凭证；</li>
 *   <li><b>条件 UPDATE 抢占</b>：{@code WHERE task_id=? AND status IN (...) AND next_retry_time <= ?}，
 *       谁把行改成 RUNNING 谁就拿到它；影响行数 0 = 别人抢到了，立即跳过。
 *       这一步<b>先提交再发 HTTP</b>（见 {@link ApiOutboundFacade#claim}），否则崩溃时会出现
 *       「请求已发出但库里一次都没试」；</li>
 *   <li><b>fencing 回写</b>：{@code WHERE task_id=? AND status='RUNNING' AND lease_token=?}，
 *       租约被接管后旧 worker 的结果自动作废。</li>
 * </ol>
 *
 * <p>为什么不用 {@code FOR UPDATE SKIP LOCKED} 一把梭：行锁会横跨整个 HTTP 调用（最长 30s），
 * 连接归还前这批行一直占着事务与连接，Druid 侧表现为连接泄漏；而条件 UPDATE 的行锁只持几十毫秒。
 *
 * <p><b>调度入口一律无参</b>，由 Quartz {@code sys_job.invoke_target} 反射调用
 * （{@code apiOutboundDispatchTask.pollDueTasks()}）。本模块不使用 {@code @Scheduled}：
 * 启用它要改共享启动类，而该仓的周期任务口径本来就是 Quartz（带执行日志与分布式互斥）。
 *
 * @author bory
 */
@Component("apiOutboundDispatchTask")
public class OutboundRetryScheduler
{
    private static final Logger log = LoggerFactory.getLogger(OutboundRetryScheduler.class);

    /** 关停等待窗口：不等待在途请求（它们靠租约过期自愈），只给一个短暂窗口 */
    private static final Duration SHUTDOWN_GRACE = Duration.ofSeconds(5);

    /** 虚拟线程执行器不需要池，但必须是同一个实例，才能统一取消与观测（实例级避免测试上下文互相关闭） */
    private final ExecutorService workers = Executors.newVirtualThreadPerTaskExecutor();

    private final ApiOutboundFacade facade;
    private final OutboundProperties props;
    private final OutboxRelay outboxRelay;
    private final RetentionCleaner retentionCleaner;

    /** 防重入：极端情况下 DB 抖动会让上一轮 poll 还没回来，重入只会放大问题 */
    private final AtomicBoolean polling = new AtomicBoolean(false);

    /** 本轮派发数（巡检与测试断言用） */
    private final AtomicLong dispatched = new AtomicLong();
    private final AtomicLong skipped = new AtomicLong();

    public OutboundRetryScheduler(ApiOutboundFacade facade, OutboundProperties props, OutboxRelay outboxRelay,
                                 RetentionCleaner retentionCleaner)
    {
        this.facade = facade;
        this.props = props;
        this.outboxRelay = outboxRelay;
        this.retentionCleaner = retentionCleaner;
    }

    /**
     * 启动自检：租约必须覆盖单次外呼最坏耗时，否则「租约过期」会和「请求还在飞」同时成立，
     * 回收重派就变成重复投递。配置口径来自 {@link OutboundProperties} 唯一命名集，不另开开关。
     */
    @PostConstruct
    public void checkLeaseCoversCallBudget()
    {
        long lease = props.getRetry().getLeaseSeconds();
        long worstCase = props.getHttp().getConnectTimeout().toSeconds()
                + props.getHttp().getReadCeiling().toSeconds();
        if (lease <= worstCase)
        {
            log.warn("外呼租约 {}s 未超过单次最坏耗时 {}s（connect+read-ceiling），租约到期回收可能造成重复投递，"
                    + "请调大 bory.outbound.retry.lease-seconds", lease, worstCase);
        }
    }

    /**
     * Quartz 入口：领取并派发一批到期任务。
     *
     * <p>入口不做 {@code @Transactional}：领取与回写各自独立提交，见类注释。
     */
    public void pollDueTasks()
    {
        if (!props.isEnabled())
        {
            return;
        }
        if (!polling.compareAndSet(false, true))
        {
            log.debug("上一轮外呼轮询未结束，本轮跳过");
            return;
        }
        try
        {
            int batchSize = Math.max(1, props.getRetry().getBatchSize());
            List<Long> candidates = facade.dueTaskIds(batchSize);
            if (candidates.isEmpty())
            {
                return;
            }
            for (Long taskId : candidates)
            {
                ApiOutboundFacade.ClaimedTask claimed = facade.claim(taskId);
                if (claimed == null)
                {
                    skipped.incrementAndGet();
                    continue;
                }
                // 派发不阻塞：HTTP 最长可达 read-ceiling，串行跑一批 = 整轮吞吐被最慢的对端决定
                workers.submit(() -> {
                    try
                    {
                        OutboundResult r = facade.runClaimed(claimed);
                        dispatched.incrementAndGet();
                        log.debug("外呼完成: taskId={} attempt={} {}", taskId, claimed.attemptNo(), r.summarize());
                    }
                    catch (Throwable t)
                    {
                        // 兜底：任何未预期异常都必须让租约自然过期回收，绝不能把行留在 RUNNING 就当作处理过
                        log.error("外呼 worker 异常: taskId={}", taskId, t);
                    }
                });
            }
        }
        catch (Exception e)
        {
            log.warn("外呼轮询失败，下一轮重试: {}", e.getMessage());
        }
        finally
        {
            polling.set(false);
        }
    }

    /**
     * Quartz 入口：Outbox 投递。与任务轮询分开，互不阻塞。
     */
    public void relayOutbox()
    {
        if (!props.isEnabled())
        {
            return;
        }
        try
        {
            outboxRelay.relayOnce();
        }
        catch (Exception e)
        {
            log.warn("Outbox 投递轮次失败: {}", e.getMessage());
        }
        try
        {
            // 每分钟顺带补发窗口内累计的死信汇总；和 Outbox 互不阻塞
            facade.flushDeadLetterDigest();
        }
        catch (Exception e)
        {
            log.warn("死信告警汇总失败: {}", e.getMessage());
        }
    }

    /**
     * Quartz 入口：回收超时租约 —— 消费者崩溃或卡死后的唯一自救手段。
     *
     * <p>没有它，一次进程被 kill 就能让任务永久停在 RUNNING，既不会被重派也不会告警。
     */
    public void reclaimExpiredLeases()
    {
        if (!props.isEnabled())
        {
            return;
        }
        try
        {
            Date now = facade.dbNow();
            int rows = facade.reclaimExpiredLeases(now);
            if (rows > 0)
            {
                log.warn("回收超时租约 {} 条（worker 崩溃或卡死）", rows);
            }
        }
        catch (Exception e)
        {
            log.warn("租约回收失败: {}", e.getMessage());
        }
    }

    /** Quartz 入口：历史清理 */
    public void cleanExpiredTasks()
    {
        if (!props.isEnabled())
        {
            return;
        }
        retentionCleaner.cleanExpiredSuccessTasks();
    }

    /**
     * 同步跑一轮并等待 worker 结束 —— 只给测试和运维手工触发用。
     *
     * <p>生产路径不等待：等待会把「调度线程」变成瓶颈，而本类的吞吐上限就是
     * {@code batchSize / poll-interval}，这是轮询模型的固有天花板（见交付说明）。
     */
    public OutboundResult runOneNow(Long taskId, long awaitMillis)
    {
        ApiOutboundFacade.ClaimedTask claimed = facade.claim(taskId);
        if (claimed == null)
        {
            return OutboundResult.fail(OutboundOutcome.REJECTED_BULKHEAD, 0, "CLAIM_LOST",
                    "任务已被其他实例领取或未到执行时间", 0L);
        }
        java.util.concurrent.Future<OutboundResult> f = workers.submit(() -> facade.runClaimed(claimed));
        try
        {
            return f.get(Math.max(1L, awaitMillis), TimeUnit.MILLISECONDS);
        }
        catch (Exception e)
        {
            f.cancel(true);
            return OutboundResult.fail(OutboundOutcome.INTERRUPTED, 0, "AWAIT_FAILED",
                    e.getClass().getSimpleName(), 0L);
        }
    }

    public long dispatchedTotal()
    {
        return dispatched.get();
    }

    public long skippedTotal()
    {
        return skipped.get();
    }

    /** 关停时调用：不等待在途请求（它们靠租约过期自愈），只给一个短暂窗口 */
    public void shutdownGracefully(Duration grace)
    {
        workers.shutdown();
        try
        {
            if (!workers.awaitTermination(Math.max(0L, grace.toMillis()), TimeUnit.MILLISECONDS))
            {
                workers.shutdownNow();
            }
        }
        catch (InterruptedException e)
        {
            workers.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    /** 容器销毁钩子：把执行器关停真正接到生命周期上，避免优雅停机时丢在途线程 */
    @PreDestroy
    public void shutdownOnDestroy()
    {
        shutdownGracefully(SHUTDOWN_GRACE);
    }
}
