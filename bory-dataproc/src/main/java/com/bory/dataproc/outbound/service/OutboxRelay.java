package com.bory.dataproc.outbound.service;

import java.time.Duration;
import java.util.Date;
import java.util.List;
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
 * <p>抢占口径与任务表一致：条件 UPDATE 把 NEW 改成 PUBLISHING，影响行数 0 就是别的实例拿走了；
 * 回写同样只允许作用于 PUBLISHING，避免把别人已发的行改回 NEW 造成二次投递。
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

    /** 真实投递通道。没有 bean 时只推进状态并记日志（本模块不绑定任何具体 MQ） */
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
        Date now = outboxMapper.selectDbNow();
        if (now == null)
        {
            now = new Date();
        }
        List<Long> ids = outboxMapper.selectRelayCandidates(now, RELAY_BATCH);
        if (ids.isEmpty())
        {
            return 0;
        }
        int published = 0;
        for (Long id : ids)
        {
            if (outboxMapper.claimOne(id, now) != 1)
            {
                continue;
            }
            ApiOutboundOutbox event = outboxMapper.selectById(id);
            if (event == null || !"PUBLISHING".equals(event.getStatus()))
            {
                log.warn("Outbox 回读异常，跳过: id={}", id);
                continue;
            }
            try
            {
                if (publisher == null)
                {
                    log.debug("未配置 OutboxPublisher，事件仅推进状态: id={} type={}", id, event.getEventType());
                }
                else
                {
                    publisher.publish(event);
                }
                if (outboxMapper.markPublished(id, now) == 1)
                {
                    published++;
                }
            }
            catch (Exception e)
            {
                handleFailure(event, e, now);
            }
        }
        return published;
    }

    private void handleFailure(ApiOutboundOutbox event, Exception e, Date now)
    {
        int attempt = event.getPublishAttempt() == null ? 1 : event.getPublishAttempt();
        boolean exhausted = attempt >= MAX_PUBLISH_ATTEMPTS;
        Date next = new Date(now.getTime() + backoff(attempt).toMillis());
        int rows = outboxMapper.markResult(event.getId(), exhausted ? "FAILED" : "NEW", next, trim(e));
        if (exhausted)
        {
            // 事件投递失败不影响外呼本体（外呼由任务表驱动），但必须看得见
            log.error("Outbox 事件投递超限转 FAILED: id={} taskId={} rows={}", event.getId(),
                    event.getTaskId(), rows, e);
        }
        else
        {
            log.warn("Outbox 事件投递失败将退避重试: id={} attempt={} cause={}", event.getId(), attempt,
                    e.getClass().getSimpleName());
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
