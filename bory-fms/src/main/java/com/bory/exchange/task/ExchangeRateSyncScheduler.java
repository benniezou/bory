package com.bory.exchange.task;

import com.bory.exchange.config.ExchangeRateProperties;
import com.bory.exchange.service.IExchangeRateSyncService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 汇率定时同步任务。
 * <p>
 * 默认每天 09:00（Asia/Shanghai）拉取一次 ECB 前一日收盘汇率。
 * 多实例部署时由同步服务内部的 Redis 锁保证只有一个节点真正执行，
 * 未抢到锁的节点按「进行中」跳过，不抛错污染调度日志。
 * </p>
 *
 * @author bory
 */
@Component
public class ExchangeRateSyncScheduler
{
    private static final Logger log = LoggerFactory.getLogger(ExchangeRateSyncScheduler.class);

    @Autowired
    private IExchangeRateSyncService syncService;

    @Autowired
    private ExchangeRateProperties properties;

    @Value("${bory.scheduler.enabled:true}")
    private boolean schedulerEnabled = true;

    @Scheduled(cron = "${exchange-rate.sync-cron:0 0 9 * * ?}", zone = "Asia/Shanghai")
    public void dailySync()
    {
        if (!schedulerEnabled || !properties.isSchedulerEnabled())
        {
            return;
        }
        try
        {
            syncService.sync("SCHEDULED");
        }
        catch (Exception e)
        {
            // 定时任务不向外抛异常：失败信息已落在同步批次与明细里，页面可直接查看
            log.warn("定时汇率同步未完成（trigger=SCHEDULED）", e);
        }
    }
}
