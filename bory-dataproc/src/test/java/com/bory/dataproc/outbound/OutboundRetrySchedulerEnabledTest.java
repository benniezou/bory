package com.bory.dataproc.outbound;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.bory.dataproc.outbound.config.OutboundProperties;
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

        scheduler.pollDueTasks();
        scheduler.relayOutbox();
        scheduler.reclaimExpiredLeases();
        scheduler.cleanExpiredTasks();

        verifyNoInteractions(facade, relay, cleaner);
    }
}
