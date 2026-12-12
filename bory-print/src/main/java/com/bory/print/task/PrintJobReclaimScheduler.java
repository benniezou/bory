package com.bory.print.task;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import com.bory.print.service.IPrintJobService;

/**
 * 打印任务 SENT 悬挂回收（Q113 / BORY-12-0327）。
 * <p>
 * claimJob 以 CAS 把待打印(0)置为已发送(1)后，代理崩溃/掉线会让任务永久停在 SENT：
 * 队列查询只取 QUEUED，无任何自动回退。本任务默认每 5 分钟扫描一轮，把 claimed_at
 * 早于 bory.print.sent-timeout-minutes（默认 10 分钟）的已发送任务退回待打印
 * （计 retry_count，达 bory.print.claim-max-retry 上限则置失败留痕）。
 * </p>
 * <p>
 * 调度注册沿用仓内模块级 @Scheduled 惯例（对齐 PurchaseAgreementExpireScheduler）：
 * 多实例由 {@code bory.scheduler.enabled} 收敛到调度节点执行；即便误开多节点，
 * 服务层逐条 CAS（eq status + eq claimed_at）也保证回收幂等，不会重复回退或覆盖回报。
 * 任务失败只记日志，不向外抛错污染调度器。
 * </p>
 *
 * @author bory
 */
@Component
public class PrintJobReclaimScheduler
{
    private static final Logger log = LoggerFactory.getLogger(PrintJobReclaimScheduler.class);

    @Autowired
    private IPrintJobService printJobService;

    @Value("${bory.scheduler.enabled:true}")
    private boolean schedulerEnabled;

    @Scheduled(cron = "${bory.print.reclaim-cron:0 */5 * * * ?}", zone = "Asia/Shanghai")
    public void reclaimTimeoutSent()
    {
        if (!schedulerEnabled)
        {
            return;
        }
        try
        {
            int count = printJobService.reclaimTimeoutSentJobs();
            if (count > 0)
            {
                log.info("打印任务 SENT 超时回收 {} 条", count);
            }
        }
        catch (Exception e)
        {
            log.warn("打印任务 SENT 超时回收未完成：{}", e.getMessage());
        }
    }
}
