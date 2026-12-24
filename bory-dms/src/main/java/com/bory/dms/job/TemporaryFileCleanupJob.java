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
 * 临时文件与过期上传会话清理任务：每小时执行。
 */
@Component
@ConditionalOnProperty(prefix = "bory.file", name = "enabled", havingValue = "true", matchIfMissing = true)
public class TemporaryFileCleanupJob
{
    private static final Logger log = LoggerFactory.getLogger(TemporaryFileCleanupJob.class);

    private final FileProperties properties;

    private final FileCleanupService cleanupService;

    @Value("${bory.scheduler.enabled:true}")
    private boolean schedulerEnabled = true;

    public TemporaryFileCleanupJob(FileProperties properties, FileCleanupService cleanupService)
    {
        this.properties = properties;
        this.cleanupService = cleanupService;
    }

    @Scheduled(cron = "${bory.file.jobs.temp-cleanup-cron:0 0 * * * ?}", zone = "Asia/Shanghai")
    public void run()
    {
        if (!schedulerEnabled || !properties.isEnabled())
        {
            return;
        }
        try
        {
            int files = cleanupService.cleanupExpiredTemporaryFiles();
            int sessions = cleanupService.cleanupExpiredUploadSessions();
            if (files > 0 || sessions > 0)
            {
                log.info("临时文件清理完成：temporaryDeleted={}, sessionsExpired={}", files, sessions);
            }
        }
        catch (Exception e)
        {
            log.warn("临时文件清理任务执行失败：{}", e.getMessage());
        }
    }
}
