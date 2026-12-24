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
 * 预览缓存清理任务：每日清理无源文件或已过期的预览缓存。
 */
@Component
@ConditionalOnProperty(prefix = "bory.file", name = "enabled", havingValue = "true", matchIfMissing = true)
public class PreviewCleanupJob
{
    private static final Logger log = LoggerFactory.getLogger(PreviewCleanupJob.class);

    private final FileProperties properties;

    private final FileCleanupService cleanupService;

    @Value("${bory.scheduler.enabled:true}")
    private boolean schedulerEnabled = true;

    public PreviewCleanupJob(FileProperties properties, FileCleanupService cleanupService)
    {
        this.properties = properties;
        this.cleanupService = cleanupService;
    }

    @Scheduled(cron = "${bory.file.jobs.preview-cleanup-cron:0 30 3 * * ?}", zone = "Asia/Shanghai")
    public void run()
    {
        if (!schedulerEnabled || !properties.isEnabled())
        {
            return;
        }
        try
        {
            int cleaned = cleanupService.cleanupPreviewCache();
            if (cleaned > 0)
            {
                log.info("预览缓存清理完成：previewCacheCleaned={}", cleaned);
            }
        }
        catch (Exception e)
        {
            log.warn("预览缓存清理任务执行失败：{}", e.getMessage());
        }
    }
}
