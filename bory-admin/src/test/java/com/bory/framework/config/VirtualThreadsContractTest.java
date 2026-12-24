package com.bory.framework.config;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.task.TaskExecutionAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/**
 * A-09：验证 spring.threads.virtual.enabled=true 经 Spring Boot 任务执行器真实落到虚拟线程，
 * 而不是只测到配置项文本存在。
 */
class VirtualThreadsContractTest
{
    @Test
    void springVirtualThreadsFlagRunsTasksOnVirtualThreads() throws Exception
    {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(TaskExecutionAutoConfiguration.class))
                .withPropertyValues("spring.threads.virtual.enabled=true")
                .run(context -> {
                    assertNull(context.getStartupFailure(),
                            "任务执行器自动配置失败：" + context.getStartupFailure());
                    Executor executor = context.getBean("applicationTaskExecutor", Executor.class);
                    Boolean virtual = CompletableFuture.supplyAsync(
                            () -> Thread.currentThread().isVirtual(), executor)
                            .get(5, TimeUnit.SECONDS);
                    assertTrue(Boolean.TRUE.equals(virtual),
                            "spring.threads.virtual.enabled=true 时任务必须运行在虚拟线程上");
                });
    }
}
