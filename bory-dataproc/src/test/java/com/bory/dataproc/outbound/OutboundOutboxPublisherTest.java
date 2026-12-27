package com.bory.dataproc.outbound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Date;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;

import com.bory.common.event.BoryDomainEventBus;
import com.bory.dataproc.outbound.config.OutboundGatewayConfiguration;
import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.domain.ApiOutboundOutbox;
import com.bory.dataproc.outbound.event.ApiOutboundOutboxEvent;
import com.bory.dataproc.outbound.event.SpringOutboxEventPublisher;
import com.bory.dataproc.outbound.service.OutboxRelay;

/**
 * 默认 OutboxPublisher 装配与真实事件发布测试。
 *
 * <p>证明默认 bean 真的通过领域事件总线发布 {@link ApiOutboundOutboxEvent}，
 * OutboxRelay 会调用它，且部署侧自定义 {@code OutboxPublisher} bean 可以覆盖默认实现。
 */
@DisplayName("外呼 OutboxPublisher 装配：默认事件发布与测试覆盖")
class OutboundOutboxPublisherTest
{
    @Test
    @DisplayName("默认 OutboxPublisher bean 存在并发布 ApiOutboundOutboxEvent")
    void defaultPublisherBeanPublishesDomainEvent() throws Exception
    {
        try (AnnotationConfigApplicationContext ctx = context())
        {
            OutboxRelay.OutboxPublisher publisher = ctx.getBean(OutboxRelay.OutboxPublisher.class);
            assertInstanceOf(SpringOutboxEventPublisher.class, publisher);
            EventCollector collector = ctx.getBean(EventCollector.class);

            ApiOutboundOutbox row = outboxRow(101L, 202L, "TASK_SUBMITTED");
            row.setPublishAttempt(1);
            publisher.publish(row);

            assertEquals(1, collector.events.size());
            ApiOutboundOutboxEvent event = collector.events.get(0);
            assertEquals(101L, event.getEventId());
            assertEquals(202L, event.getTaskId());
            assertEquals("TASK_SUBMITTED", event.getEventType());
            assertEquals("{\"taskId\":\"202\"}", event.getPayloadJson());
            assertEquals(1, event.getPublishAttempt());
            assertNotNull(event.getOccurredAt());
        }
    }

    @Test
    @DisplayName("自定义 OutboxPublisher bean 覆盖默认装配，且不重复注册")
    void customPublisherBeanOverridesDefault()
    {
        try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext())
        {
            ctx.registerBean(OutboxRelay.OutboxPublisher.class, CustomPublisher::new);
            ctx.register(OutboundGatewayConfiguration.class, TestWiring.class);
            ctx.refresh();

            assertEquals(1, ctx.getBeansOfType(OutboxRelay.OutboxPublisher.class).size(),
                    "自定义 OutboxPublisher 存在时不得再装配默认实现");
            assertSame(ctx.getBean(CustomPublisher.class), ctx.getBean(OutboxRelay.OutboxPublisher.class));
            assertNotNull(ctx.getBean(EventCollector.class), "领域事件监听器应正常装配");
        }
    }

    @Test
    @DisplayName("OutboxRelay 投递时真实调用默认 OutboxPublisher，发布匹配事件并落 PUBLISHED")
    void relayInvokesRealDefaultPublisher() throws Exception
    {
        try (OutboundTestHarness db = OutboundTestHarness.open("pub_" + System.nanoTime());
             AnnotationConfigApplicationContext ctx = context())
        {
            EventCollector collector = ctx.getBean(EventCollector.class);
            Date now = db.outboxMapper.selectDbNow();
            ApiOutboundOutbox row = outboxRow(88001L, 99001L, "TASK_SUBMITTED");
            row.setStatus("NEW");
            row.setPublishAttempt(0);
            row.setNextAttemptTime(now);
            row.setGmtCreate(now);
            db.outboxMapper.insert(row);

            OutboxRelay relay = new OutboxRelay(db.outboxMapper, db.props);
            relay.setPublisher(ctx.getBean(OutboxRelay.OutboxPublisher.class));

            assertEquals(1, relay.relayOnce(), "真实默认 publisher 被调用后应返回成功条数 1");
            assertEquals(1, collector.events.size(), "领域事件监听器必须收到发布事件");
            ApiOutboundOutboxEvent event = collector.events.get(0);
            assertEquals(88001L, event.getEventId());
            assertEquals(99001L, event.getTaskId());
            assertEquals("TASK_SUBMITTED", event.getEventType());
            assertEquals("{\"taskId\":\"99001\"}", event.getPayloadJson());
            assertEquals(1, event.getPublishAttempt());

            ApiOutboundOutbox done = db.outboxMapper.selectById(88001L);
            assertEquals("PUBLISHED", done.getStatus());
            assertNotNull(done.getPublishTime());
        }
    }

    private static AnnotationConfigApplicationContext context()
    {
        AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext();
        ctx.register(OutboundGatewayConfiguration.class, TestWiring.class);
        ctx.refresh();
        return ctx;
    }

    private static ApiOutboundOutbox outboxRow(Long id, Long taskId, String eventType)
    {
        ApiOutboundOutbox row = new ApiOutboundOutbox();
        row.setId(id);
        row.setTaskId(taskId);
        row.setEventType(eventType);
        row.setPayloadJson("{\"taskId\":\"" + taskId + "\"}");
        row.setStatus("NEW");
        return row;
    }

    @Configuration(proxyBeanMethods = false)
    static class TestWiring
    {
        @Bean
        OutboundProperties outboundProperties()
        {
            return new OutboundProperties();
        }

        @Bean
        BoryDomainEventBus boryDomainEventBus(ApplicationContext applicationContext)
        {
            return new BoryDomainEventBus(applicationContext);
        }

        @Bean
        EventCollector eventCollector()
        {
            return new EventCollector();
        }
    }

    static class EventCollector
    {
        final List<ApiOutboundOutboxEvent> events = new CopyOnWriteArrayList<>();

        @EventListener
        public void on(ApiOutboundOutboxEvent event)
        {
            events.add(event);
        }
    }

    static class CustomPublisher implements OutboxRelay.OutboxPublisher
    {
        @Override
        public void publish(ApiOutboundOutbox event)
        {
            // 只为证明默认 bean 被覆盖；真正业务覆盖会桥接 MQ/Redis
        }
    }
}
