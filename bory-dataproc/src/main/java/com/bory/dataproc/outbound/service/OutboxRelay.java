package com.bory.dataproc.outbound.service;

import java.time.Duration;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.domain.ApiOutboundOutbox;
import com.bory.dataproc.outbound.mapper.ApiOutboundOutboxMapper;

/**
 * Outbox 投递器（P-05 补齐件）：把同事务落库的事件真正发出去。
 *
 * <p>为什么需要它而不是「写完任务直接调 MQ」：双写必然出现「库里有、MQ 没有」或反过来，
 * 而这两种情况都没有可判定的修复手段。Outbox 把「要不要发」与「发没发成功」拆成两段，
 * 前者与业务同事务（可靠），后者可重试、可观测、可对账。
 *
 * <p>抢占口径与任务表一致：条件 UPDATE 把到期 NEW 或租约已过期的 PUBLISHING 改成 PUBLISHING，
 * 写入新租约并递增 publish_attempt，影响行数 0 就是别的实例拿走了。回写条件绑定领取时的
 * publish_attempt（fencing），旧 worker 即使超时后恢复也覆盖不了新领取；成功时 publish_time
 * 使用发布完成后重新读取的 DB 时钟，避免把慢投递记成轮次开始时刻。
 *
 * <p>无参入口 {@link #relayOnce()} 供 Quartz {@code sys_job.invoke_target} 反射调用；
 * 本模块不加 {@code @Scheduled}，因为那需要改共享启动类（{@code @EnableScheduling}）。
 *
 * @author bory
 */
@Component
public class OutboxRelay
{
    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    /** 单轮最多处理条数：一次吞太多会把连接占住，投递本身是网络操作 */
    private static final int RELAY_BATCH = 50;
    /** 事件投递重试上限，超过转 FAILED 交巡检，不死循环 */
    private static final int MAX_PUBLISH_ATTEMPTS = 8;

    private final ApiOutboundOutboxMapper outboxMapper;
    private final OutboundProperties props;

    /** 真实投递通道。未配置时事件保持 NEW 不推进，避免无消费者却假装已发布 */
    private OutboxPublisher publisher;

    public OutboxRelay(ApiOutboundOutboxMapper outboxMapper, OutboundProperties props)
    {
        this.outboxMapper = outboxMapper;
        this.props = props;
    }

    /** 事件投递通道 */
    public interface OutboxPublisher
    {
        /**
         * @param event 事件行（payloadJson 已确定）
         * @throws Exception 投递失败，由本类退避重试
         */
        void publish(ApiOutboundOutbox event) throws Exception;
    }

    @Autowired(required = false)
    public void setPublisher(OutboxPublisher publisher)
    {
        this.publisher = publisher;
    }

    /** Quartz 入口（必须无参） */
    public void relayDueEvents()
    {
        int n = relayOnce();
        if (n > 0)
        {
            log.info("外呼 Outbox 本轮投递 {} 条", n);
        }
    }

    /**
     * @return 本轮成功发布的事件数
     */
    public int relayOnce()
    {
        if (publisher == null)
        {
            log.debug("未配置 OutboxPublisher，本轮不推进任何事件状态");
            return 0;
        }
        Date now = outboxMapper.selectDbNow();
        if (now == null)
        {
            now = new Date();
        }
        // 租约过期且已达最大尝试次数的事件不再无限抢占，收口为 FAILED 交给巡检
        int exhausted = outboxMapper.failExhaustedPublishing(now, MAX_PUBLISH_ATTEMPTS);
        if (exhausted > 0)
        {
            log.error("Outbox 租约过期且已达最大尝试次数转 FAILED: {} 条", exhausted);
        }
        List<Long> ids = outboxMapper.selectRelayCandidates(now, RELAY_BATCH);
        if (ids.isEmpty())
        {
            return 0;
        }
        long leaseMillis = Math.max(0L, (long) props.getRetry().getLeaseSeconds()) * 1000L;
        int published = 0;
        for (Long id : ids)
        {
            String claimOwner = "ob-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
            Date leaseUntil = new Date(now.getTime() + leaseMillis);
            if (outboxMapper.claimOne(id, now, leaseUntil, claimOwner) != 1)
            {
                continue;
            }
            ApiOutboundOutbox event = outboxMapper.selectById(id);
            if (event == null || !"PUBLISHING".equals(event.getStatus())
                    || !claimOwner.equals(event.getLeaseOwner()) || event.getPublishAttempt() == null)
            {
                log.warn("Outbox 回读异常或领取已被接管，跳过: id={}", id);
                continue;
            }
            int attempt = event.getPublishAttempt();
            try
            {
                publisher.publish(event);
                // 完成时刻：发布结束后重新读 DB 时钟，不能沿用轮次开始 now（慢投递会记早）
                Date completedAt = outboxMapper.selectDbNow();
                if (completedAt == null)
                {
                    completedAt = new Date();
                }
                if (outboxMapper.markPublished(id, attempt, completedAt) == 1)
                {
                    published++;
                }
                else
                {
                    log.warn("Outbox 发布成功但回写被 fencing 拒绝: id={} attempt={}", id, attempt);
                }
            }
            catch (Exception e)
            {
                handleFailure(event, e, attempt, now);
            }
        }
        return published;
    }

    private void handleFailure(ApiOutboundOutbox event, Exception e, int attempt, Date now)
    {
        boolean exhausted = attempt >= MAX_PUBLISH_ATTEMPTS;
        Date next = new Date(now.getTime() + backoff(attempt).toMillis());
        int rows = outboxMapper.markResult(event.getId(), attempt, exhausted ? "FAILED" : "NEW", next, trim(e));
        if (exhausted)
        {
            // 事件投递失败不影响外呼本体（外呼由任务表驱动），但必须看得见
            log.error("Outbox 事件投递超限转 FAILED: id={} taskId={} rows={}", event.getId(),
                    event.getTaskId(), rows, e);
        }
        else
        {
            log.warn("Outbox 事件投递失败将退避重试: id={} attempt={} rows={} cause={}", event.getId(), attempt,
                    rows, e.getClass().getSimpleName());
        }
    }

    private Duration backoff(int attempt)
    {
        Duration base = props.getRetry().getBaseDelay();
        double ms = base.toMillis() * Math.pow(2.0D, Math.min(6, Math.max(0, attempt - 1)));
        double capped = Math.min(ms, props.getRetry().getMaxDelay().toMillis());
        double jitter = 1.0D + (ThreadLocalRandom.current().nextDouble() * 2 - 1) * props.getRetry().getJitterRatio();
        return Duration.ofMillis(Math.max(200L, (long) (capped * jitter)));
    }

    private static String trim(Exception e)
    {
        String m = e.getClass().getSimpleName() + ": " + (e.getMessage() == null ? "" : e.getMessage());
        return m.length() > 500 ? m.substring(0, 500) : m;
    }
}
