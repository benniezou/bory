package com.bory.exchange.task;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.lang.reflect.Field;

import com.bory.exchange.config.ExchangeRateProperties;
import com.bory.exchange.service.IExchangeRateSyncService;
import org.junit.jupiter.api.Test;

/**
 * START-02-02：非调度节点（bory.scheduler.enabled=false）不得触发汇率定时同步。
 */
class ExchangeRateSyncSchedulerSwitchTest
{
    @Test
    void dailySyncSkipsWhenSchedulerDisabled() throws Exception
    {
        IExchangeRateSyncService syncService = mock(IExchangeRateSyncService.class);
        ExchangeRateSyncScheduler scheduler = scheduler(syncService, true);
        setField(scheduler, "schedulerEnabled", false);

        scheduler.dailySync();

        verifyNoInteractions(syncService);
    }

    @Test
    void dailySyncSkipsWhenExchangeRateSchedulerDisabled() throws Exception
    {
        IExchangeRateSyncService syncService = mock(IExchangeRateSyncService.class);
        ExchangeRateSyncScheduler scheduler = scheduler(syncService, false);
        setField(scheduler, "schedulerEnabled", true);

        scheduler.dailySync();

        verifyNoInteractions(syncService);
    }

    @Test
    void dailySyncRunsWhenBothSwitchesEnabled() throws Exception
    {
        IExchangeRateSyncService syncService = mock(IExchangeRateSyncService.class);
        ExchangeRateSyncScheduler scheduler = scheduler(syncService, true);
        setField(scheduler, "schedulerEnabled", true);

        scheduler.dailySync();

        verify(syncService).sync("SCHEDULED");
    }

    private static ExchangeRateSyncScheduler scheduler(IExchangeRateSyncService syncService,
            boolean exchangeSchedulerEnabled) throws Exception
    {
        ExchangeRateProperties properties = new ExchangeRateProperties();
        properties.setSchedulerEnabled(exchangeSchedulerEnabled);
        ExchangeRateSyncScheduler scheduler = new ExchangeRateSyncScheduler();
        setField(scheduler, "syncService", syncService);
        setField(scheduler, "properties", properties);
        return scheduler;
    }

    private static void setField(Object target, String name, Object value) throws Exception
    {
        Field field;
        try
        {
            field = target.getClass().getDeclaredField(name);
        }
        catch (NoSuchFieldException e)
        {
            throw new AssertionError("缺少字段 " + name + "，任务未受 bory.scheduler.enabled 控制", e);
        }
        field.setAccessible(true);
        field.set(target, value);
        if (value instanceof Boolean expected)
        {
            assertEquals(expected, field.get(target));
        }
    }
}
