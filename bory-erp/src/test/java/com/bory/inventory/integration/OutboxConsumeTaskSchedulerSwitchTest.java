package com.bory.inventory.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.lang.reflect.Field;

import com.bory.inventory.mapper.InventoryBalanceMapper;
import com.bory.inventory.mapper.OutboxMapper;
import com.bory.inventory.service.IInventoryPostingService;
import org.junit.jupiter.api.Test;

/**
 * START-02-02：QMS 发件箱消费属调度任务，非调度节点不得轮询消费。
 */
class OutboxConsumeTaskSchedulerSwitchTest
{
    @Test
    void consumeSkipsWhenSchedulerDisabled() throws Exception
    {
        OutboxMapper outboxMapper = mock(OutboxMapper.class);
        OutboxConsumeTask task = new OutboxConsumeTask();
        setField(task, "outboxMapper", outboxMapper);
        setField(task, "balanceMapper", mock(InventoryBalanceMapper.class));
        setField(task, "postingService", mock(IInventoryPostingService.class));
        setField(task, "schedulerEnabled", false);

        task.consume();

        verifyNoInteractions(outboxMapper);
    }

    @Test
    void consumeRunsWhenSchedulerEnabled() throws Exception
    {
        OutboxMapper outboxMapper = mock(OutboxMapper.class);
        OutboxConsumeTask task = new OutboxConsumeTask();
        setField(task, "outboxMapper", outboxMapper);
        setField(task, "balanceMapper", mock(InventoryBalanceMapper.class));
        setField(task, "postingService", mock(IInventoryPostingService.class));
        setField(task, "schedulerEnabled", true);

        task.consume();

        verify(outboxMapper).selectConsumable(org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.any(java.util.Date.class),
                org.mockito.ArgumentMatchers.anyInt());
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
