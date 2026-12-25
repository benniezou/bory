package com.bory.dataproc.outbound;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.util.Date;
import java.util.concurrent.RejectedExecutionException;

import jakarta.annotation.PreDestroy;

import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.domain.ApiOutboundTask;
import com.bory.dataproc.outbound.service.ApiOutboundFacade;
import com.bory.dataproc.outbound.service.OutboxRelay;
import com.bory.dataproc.outbound.service.RetentionCleaner;
import com.bory.dataproc.outbound.task.OutboundRetryScheduler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("外呼调度入口：总开关关闭时一律不触达依赖（R8-OUTBOUND-7）")
class OutboundRetrySchedulerEnabledTest
{
    @Test
    @DisplayName("enabled=false 时四个 Quartz 入口都直接返回，不访问数据库或清理组件")
    void allSchedulerEntriesRespectDisabledSwitch()
    {
        OutboundProperties props = new OutboundProperties();
        props.setEnabled(false);
        ApiOutboundFacade facade = mock(ApiOutboundFacade.class);
        OutboxRelay relay = mock(OutboxRelay.class);
        RetentionCleaner cleaner = mock(RetentionCleaner.class);
        OutboundRetryScheduler scheduler = new OutboundRetryScheduler(facade, props, relay, cleaner);
        try
        {
            scheduler.pollDueTasks();
            scheduler.relayOutbox();
            scheduler.reclaimExpiredLeases();
            scheduler.cleanExpiredTasks();

            verifyNoInteractions(facade, relay, cleaner);
        }
        finally
        {
            scheduler.shutdownOnDestroy();
        }
    }

    @Test
    @DisplayName("enabled=true 时 relayOutbox 调 OutboxRelay 并补发死信汇总；relay 抛异常也补发")
    void relayOutboxFlushesDigestEvenIfRelayFails()
    {
        OutboundProperties props = new OutboundProperties();
        props.setEnabled(true);
        ApiOutboundFacade facade = mock(ApiOutboundFacade.class);
        OutboxRelay relay = mock(OutboxRelay.class);
        RetentionCleaner cleaner = mock(RetentionCleaner.class);
        OutboundRetryScheduler scheduler = new OutboundRetryScheduler(facade, props, relay, cleaner);
        try
        {
            when(relay.relayOnce()).thenReturn(1);
            scheduler.relayOutbox();
            verify(relay).relayOnce();
            verify(facade).flushDeadLetterDigest();

            reset(relay, facade);
            when(relay.relayOnce()).thenThrow(new IllegalStateException("relay boom"));
            scheduler.relayOutbox();
            verify(relay).relayOnce();
            verify(facade).flushDeadLetterDigest();
        }
        finally
        {
            scheduler.shutdownOnDestroy();
        }
    }

    @Test
    @DisplayName("@PreDestroy 已接到 shutdownGracefully：容器销毁后 worker 执行器拒绝新任务")
    void preDestroyShutsDownWorkers() throws Exception
    {
        OutboundProperties props = new OutboundProperties();
        props.setEnabled(true);
        ApiOutboundFacade facade = mock(ApiOutboundFacade.class);
        OutboxRelay relay = mock(OutboxRelay.class);
        RetentionCleaner cleaner = mock(RetentionCleaner.class);
        when(facade.claim(1L)).thenReturn(new ApiOutboundFacade.ClaimedTask(
                new ApiOutboundTask(), "lease-1", 1, new Date()));
        OutboundRetryScheduler scheduler = new OutboundRetryScheduler(facade, props, relay, cleaner);
        try
        {
            Method destroy = OutboundRetryScheduler.class.getMethod("shutdownOnDestroy");
            assertTrue(destroy.isAnnotationPresent(PreDestroy.class),
                    "shutdownGracefully 仍未接到生命周期，容器停机不会关闭 workers");
            scheduler.shutdownOnDestroy();
            assertThrows(RejectedExecutionException.class, () -> scheduler.runOneNow(1L, 1000L),
                    "shutdownGracefully 未真正关闭 worker 执行器");
        }
        finally
        {
            scheduler.shutdownOnDestroy();
        }
    }
}
