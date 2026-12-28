package com.bory.framework.idempotency;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * erp_idempotency_record 定时过期清理，避免单机长期运行后表持续膨胀；
 * 与业务定时任务共用 {@code bory.scheduler.enabled} 总开关。
 */
@Component
public class IdempotencyCleanupScheduler
{
    private static final Logger log = LoggerFactory.getLogger(IdempotencyCleanupScheduler.class);

    private final IdempotencyStore store;

    @Value("${bory.scheduler.enabled:true}")
    private boolean schedulerEnabled = true;

    public IdempotencyCleanupScheduler(IdempotencyStore store)
    {
        this.store = store;
    }

    @Scheduled(cron = "${bory.idempotency.cleanup-cron:0 30 2 * * ?}", zone = "Asia/Shanghai")
    public void cleanupExpired()
    {
        if (!schedulerEnabled)
        {
            return;
        }
        try
        {
            int removed = store.cleanupExpired();
            if (removed > 0)
            {
                log.info("幂等过期记录清理完成: removed={}", removed);
            }
        }
        catch (Exception e)
        {
            log.warn("幂等过期记录定时清理失败", e);
        }
    }
}
