package com.bory.dataproc.outbound.event;

import java.util.Objects;

import com.bory.common.event.BoryDomainEventBus;
import com.bory.dataproc.outbound.domain.ApiOutboundOutbox;
import com.bory.dataproc.outbound.service.OutboxRelay;

/**
 * 基于 Spring 领域事件总线的默认 {@link OutboxRelay.OutboxPublisher} 实现。
 *
 * <p>{@link BoryDomainEventBus} 实现 {@code ApplicationEventPublisher}，这里发布
 * {@link ApiOutboundOutboxEvent}。同步监听器抛出的异常会沿 {@code publishEvent} 原样上抛，
 * 由 {@link OutboxRelay} 按退避重试或转 FAILED —— 不会被当成“已发布成功”；没有注册监听器
 * 时事件发布本身仍会完成（本地事件总线语义），不依赖 Redis/MQ 即可启动和跑单测，
 * 部署侧可通过注册自己的 {@code OutboxPublisher} bean 覆盖本默认实现。
 *
 * @author bory
 */
public class SpringOutboxEventPublisher implements OutboxRelay.OutboxPublisher
{
    private final BoryDomainEventBus eventBus;

    public SpringOutboxEventPublisher(BoryDomainEventBus eventBus)
    {
        this.eventBus = Objects.requireNonNull(eventBus, "eventBus");
    }

    @Override
    public void publish(ApiOutboundOutbox event) throws Exception
    {
        if (event == null)
        {
            throw new IllegalArgumentException("Outbox 事件行不能为空");
        }
        eventBus.publishEvent(ApiOutboundOutboxEvent.from(event));
    }
}
