package com.bory.framework.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/**
 * Spring 原生调度统一开关与调度线程池配置。
 * <p>
 * 定时调度属于应用基础设施能力，由 framework 层统一启用，
 * 避免业务模块各自挂载 @EnableScheduling 导致装配顺序和职责混乱。
 * </p>
 * <p>
 * 显式声明多线程 TaskScheduler，避免 fixedDelay 任务共享默认单线程调度池，
 * 长任务拖住调度心跳；线程池大小与线程名前缀沿用 Spring Boot 标准属性
 * {@code spring.task.scheduling.*}。
 * </p>
 *
 * @author bory
 */
@Configuration
@EnableScheduling
public class SchedulingConfig
{
    /**
     * 调度线程池：默认 4 线程，可通过 spring.task.scheduling.pool.size /
     * spring.task.scheduling.thread-name-prefix 覆盖；关闭时等待在途任务收尾，避免被中断。
     */
    @Bean
    public ThreadPoolTaskScheduler taskScheduler(
            @Value("${spring.task.scheduling.pool.size:4}") int poolSize,
            @Value("${spring.task.scheduling.thread-name-prefix:bory-scheduling-}") String threadNamePrefix)
    {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(poolSize);
        scheduler.setThreadNamePrefix(threadNamePrefix);
        scheduler.setWaitForTasksToCompleteOnShutdown(true);
        scheduler.setAwaitTerminationSeconds(30);
        return scheduler;
    }
}
