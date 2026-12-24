package com.bory.dms.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import com.bory.dms.config.FileProperties;
import com.bory.dms.service.FileCleanupService;

/**
 * 孤立文件与无引用物理对象清理任务：每日执行。
 */
@Component
@ConditionalOnProperty(prefix = "bory.file", name = "enabled", havingValue = "true", matchIfMissing = true)
public class OrphanFileCleanupJob
{
    private static final Logger log = LoggerFactory.getLogger(OrphanFileCleanupJob.class);

    private final FileProperties properties;

    private final FileCleanupService cleanupService;

    @Value("${bory.scheduler.enabled:true}")
    private boolean schedulerEnabled = true;

    public OrphanFileCleanupJob(FileProperties properties, FileCleanupService cleanupService)
    {
        this.properties = properties;
        this.cleanupService = cleanupService;
    }

    @Scheduled(cron = "${bory.file.jobs.orphan-cleanup-cron:0 30 2 * * ?}", zone = "Asia/Shanghai")
    public void run()
    {
        if (!schedulerEnabled || !properties.isEnabled())
        {
            return;
        }
        try
        {
            int files = cleanupService.cleanupOrphanFiles();
            int blobs = cleanupService.cleanupUnreferencedBlobs();
            if (files > 0 || blobs > 0)
            {
                log.info("孤立文件清理完成：orphanDeleted={}, blobsCleaned={}", files, blobs);
            }
        }
        catch (Exception e)
        {
            log.warn("孤立文件清理任务执行失败：{}", e.getMessage());
        }
    }
}
