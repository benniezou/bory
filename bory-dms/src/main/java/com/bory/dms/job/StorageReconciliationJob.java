package com.bory.dms.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import com.bory.dms.config.FileProperties;
import com.bory.dms.service.FileCleanupService;
import com.bory.dms.service.FileCleanupService.ReconcileResult;

/**
 * 存储对账任务：每日核对数据库记录与物理对象（缺失、大小/哈希不一致、孤立对象、遗留删除重试）。
 */
@Component
@ConditionalOnProperty(prefix = "bory.file", name = "enabled", havingValue = "true", matchIfMissing = true)
public class StorageReconciliationJob
{
    private static final Logger log = LoggerFactory.getLogger(StorageReconciliationJob.class);

    private final FileProperties properties;

    private final FileCleanupService cleanupService;

    @Value("${bory.scheduler.enabled:true}")
    private boolean schedulerEnabled = true;

    public StorageReconciliationJob(FileProperties properties, FileCleanupService cleanupService)
    {
        this.properties = properties;
        this.cleanupService = cleanupService;
    }

    @Scheduled(cron = "${bory.file.jobs.storage-reconcile-cron:0 0 3 * * ?}", zone = "Asia/Shanghai")
    public void run()
    {
        if (!schedulerEnabled || !properties.isEnabled())
        {
            return;
        }
        try
        {
            ReconcileResult result = cleanupService.reconcileStorage();
            log.info("存储对账完成：checked={}, quarantined={}, orphanMoved={}, retriedDeletions={}",
                    result.getChecked(), result.getQuarantined(), result.getOrphanMoved(), result.getRetriedDeletions());
        }
        catch (Exception e)
        {
            log.warn("存储对账任务执行失败：{}", e.getMessage());
        }
    }
}
