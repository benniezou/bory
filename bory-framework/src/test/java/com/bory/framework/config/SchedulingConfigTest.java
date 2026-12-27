package com.bory.framework.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * START-02-01 / R8-FW-3：Spring 原生调度开关由 framework 基础设施层统一承载，
 * 不得散落在业务模块配置类中；调度线程池须为多线程并支持优雅关闭。
 */
class SchedulingConfigTest
{
    @Test
    void frameworkSchedulingConfigEnablesScheduling() throws Exception
    {
        Class<?> configType = Class.forName("com.bory.framework.config.SchedulingConfig");

        assertTrue(configType.isAnnotationPresent(Configuration.class),
                "SchedulingConfig 应为 @Configuration 类");
        assertNotNull(configType.getAnnotation(EnableScheduling.class),
                "SchedulingConfig 应带有 @EnableScheduling");
    }

    @Test
    void declaresPooledTaskSchedulerBean() throws Exception
    {
        Method beanMethod = SchedulingConfig.class.getMethod("taskScheduler", int.class, String.class);
        assertNotNull(beanMethod.getAnnotation(Bean.class), "taskScheduler 必须声明为 @Bean");
        assertEquals(ThreadPoolTaskScheduler.class, beanMethod.getReturnType(),
                "taskScheduler 应声明为线程池调度器");

        ThreadPoolTaskScheduler scheduler = new SchedulingConfig()
                .taskScheduler(4, "bory-test-scheduling-");

        assertInstanceOf(TaskScheduler.class, scheduler, "声明的 bean 应为 TaskScheduler");
        assertTrue(scheduler.getPoolSize() > 1,
                "调度线程池大小必须大于 1，避免 fixedDelay 任务共享单线程拖住心跳");
        assertEquals(4, scheduler.getPoolSize());
        assertEquals("bory-test-scheduling-", scheduler.getThreadNamePrefix());
    }

    @Test
    void schedulerPoolSizeIsConfigurableAndShutdownIsGraceful()
    {
        ThreadPoolTaskScheduler scheduler = new SchedulingConfig()
                .taskScheduler(6, "custom-scheduling-");

        assertEquals(6, scheduler.getPoolSize(), "调度线程池大小应随配置值生效");
        assertEquals("custom-scheduling-", scheduler.getThreadNamePrefix(), "线程名前缀应可配置");
        assertEquals(Boolean.TRUE,
                ReflectionTestUtils.getField(scheduler, "waitForTasksToCompleteOnShutdown"),
                "关闭时应等待在途调度任务完成");
        assertEquals(30_000L, ReflectionTestUtils.getField(scheduler, "awaitTerminationMillis"),
                "关闭时应设置合理的等待超时");
    }
}
