package com.bory.sop.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.bory.sop.service.ISopEffectiveSwitchService;

/**
 * SOP 生命周期定时任务（§6.2/§6.3 自裁决策：模块内 Spring @Scheduled，沿用
 * TemporaryFileCleanupJob 先例而非 Quartz sys_job——迁移/回滚随模块走，无需运维登记）。
 * <ul>
 *   <li>T2 每分钟：SCHEDULED→EFFECTIVE 到期切换 + EFFECTIVE 自然失效；SQL 带源状态守卫，重复执行幂等；</li>
 *   <li>T3 每分钟第 30 秒：签收过期消费（发布/暂停/废止遗留的 PENDING/ACKED 分批 LIMIT 500）。</li>
 * </ul>
 */
@Component
public class SopLifecycleJob
{
    private static final Logger log = LoggerFactory.getLogger(SopLifecycleJob.class);

    private final ISopEffectiveSwitchService switchService;

    @Value("${bory.scheduler.enabled:true}")
    private boolean schedulerEnabled = true;

    public SopLifecycleJob(ISopEffectiveSwitchService switchService)
    {
        this.switchService = switchService;
    }

    @Scheduled(cron = "${bory.sop.effective-switch-cron:0 * * * * ?}", zone = "Asia/Shanghai")
    public void switchEffective()
    {
        if (!schedulerEnabled)
        {
            return;
        }
        try
        {
            int promoted = switchService.switchDueScheduled();
            int expired = switchService.expireNaturalVersions();
            if (promoted > 0 || expired > 0)
            {
                log.info("SOP T2 到期切换完成：promoted={}, naturalExpired={}", promoted, expired);
            }
        }
        catch (Exception e)
        {
            log.error("SOP T2 到期切换失败（下一分钟幂等重试）：{}", e.getMessage(), e);
        }
    }

    @Scheduled(cron = "${bory.sop.ack-expire-cron:30 * * * * ?}", zone = "Asia/Shanghai")
    public void sweepAckExpire()
    {
        if (!schedulerEnabled)
        {
            return;
        }
        try
        {
            int swept = switchService.sweepStaleAcks();
            if (swept > 0)
            {
                log.info("SOP T3 签收过期兜底扫描完成：versionsSwept={}", swept);
            }
        }
        catch (Exception e)
        {
            log.warn("SOP T3 签收过期扫描失败：{}", e.getMessage());
        }
    }
}
