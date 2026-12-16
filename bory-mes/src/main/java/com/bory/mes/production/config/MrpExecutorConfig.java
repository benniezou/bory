package com.bory.mes.production.config;

import java.util.concurrent.ThreadPoolExecutor;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * MRP 联动重算线程池
 * <p>
 * 核心与最大线程都固定为 1：全量运算本身有「全局 RUNNING 软互斥 + 计划 running_run_id
 * CAS」闸门，多线程并发只会互相撞门报「已有批次在执行」，串行队列反而吞吐更稳。
 * 队列满时丢弃最旧任务而不是抛异常：联动重算是「最终一致」的补算，
 * 丢掉的任务会被下一次工单事件或人工运算覆盖，不能阻塞业务主流程。
 * </p>
 *
 * @author bory
 * @date 2026-12-03
 */
@Configuration
public class MrpExecutorConfig
{
    /** 待重算任务队列容量：一个任务就是一次全量运算，积压超过该值说明运算能力不足 */
    private static final int QUEUE_CAPACITY = 200;

    @Bean("mrpExecutor")
    public ThreadPoolTaskExecutor mrpExecutor()
    {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(QUEUE_CAPACITY);
        executor.setThreadNamePrefix("mrp-recalc-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.DiscardOldestPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(60);
        executor.initialize();
        return executor;
    }
}
