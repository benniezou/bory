package com.bory.framework.idempotency;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import org.junit.jupiter.api.Test;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * 幂等记录定时清理：受 {@code bory.scheduler.enabled} 总开关控制，默认 02:30 执行，清理异常不能打断调度线程。
 */
class IdempotencyCleanupSchedulerTest
{
    @Test
    void cleanupRunsWhenSchedulerEnabled() throws Exception
    {
        StubStore store = new StubStore();
        IdempotencyCleanupScheduler scheduler = new IdempotencyCleanupScheduler(store);
        setSchedulerEnabled(scheduler, true);

        scheduler.cleanupExpired();

        assertEquals(1, store.calls);
    }

    @Test
    void cleanupSkipsWhenSchedulerDisabled() throws Exception
    {
        StubStore store = new StubStore();
        IdempotencyCleanupScheduler scheduler = new IdempotencyCleanupScheduler(store);
        setSchedulerEnabled(scheduler, false);

        scheduler.cleanupExpired();

        assertEquals(0, store.calls);
    }

    @Test
    void cleanupSwallowsFailureToProtectSchedulerThread() throws Exception
    {
        StubStore store = new StubStore();
        store.failure = new IllegalStateException("db unavailable");
        IdempotencyCleanupScheduler scheduler = new IdempotencyCleanupScheduler(store);
        setSchedulerEnabled(scheduler, true);

        assertDoesNotThrow(scheduler::cleanupExpired);
        assertEquals(1, store.calls);
    }

    @Test
    void cleanupRunsAtTwoThirtySeparateFromDailyReconcile() throws Exception
    {
        Method method = IdempotencyCleanupScheduler.class.getMethod("cleanupExpired");
        Scheduled scheduled = method.getAnnotation(Scheduled.class);

        assertEquals("${bory.idempotency.cleanup-cron:0 30 2 * * ?}", scheduled.cron());
        assertEquals("Asia/Shanghai", scheduled.zone());
    }

    private static void setSchedulerEnabled(IdempotencyCleanupScheduler scheduler, boolean value) throws Exception
    {
        Field field = IdempotencyCleanupScheduler.class.getDeclaredField("schedulerEnabled");
        field.setAccessible(true);
        field.setBoolean(scheduler, value);
    }

    private static final class StubStore extends IdempotencyStore
    {
        private int calls;

        private RuntimeException failure;

        @Override
        public int cleanupExpired()
        {
            calls++;
            if (failure != null)
            {
                throw failure;
            }
            return 3;
        }
    }
}
