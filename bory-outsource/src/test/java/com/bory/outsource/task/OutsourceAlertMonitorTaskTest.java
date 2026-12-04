package com.bory.outsource.task;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.lang.reflect.InvocationHandler;
import java.util.concurrent.atomic.AtomicInteger;

import com.bory.outsource.service.IOutsourceAlertService;
import com.bory.outsource.support.OutsourceTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 预警巡检 Task Bean 单测：委托服务、入口吞异常不让 Quartz 停摆。
 *
 * @author bory
 * @date 2026-12-02
 */
class OutsourceAlertMonitorTaskTest
{
    @Test
    @DisplayName("monitor：委托预警服务执行巡检")
    void monitorDelegatesToService() throws Exception
    {
        AtomicInteger calls = new AtomicInteger();
        OutsourceAlertMonitorTask task = new OutsourceAlertMonitorTask();
        OutsourceTestSupport.inject(task, "alertService", alertService(() -> calls.incrementAndGet()));

        task.monitor();

        assertEquals(1, calls.get());
    }

    @Test
    @DisplayName("monitor：服务异常被入口吞掉，不向 Quartz 抛出")
    void monitorSwallowsException() throws Exception
    {
        OutsourceAlertMonitorTask task = new OutsourceAlertMonitorTask();
        OutsourceTestSupport.inject(task, "alertService", alertService(() -> {
            throw new IllegalStateException("inspect failed");
        }));

        assertDoesNotThrow(task::monitor);
    }

    private IOutsourceAlertService alertService(Runnable action)
    {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("monitor".equals(method.getName()))
            {
                action.run();
            }
            return null;
        };
        return OutsourceTestSupport.proxy(IOutsourceAlertService.class, handler);
    }
}
