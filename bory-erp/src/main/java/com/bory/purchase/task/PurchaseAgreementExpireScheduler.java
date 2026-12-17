package com.bory.purchase.task;

import com.bory.purchase.service.IPurchaseAgreementService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 采购协议到期自动过期任务（BORY-12-0154）。
 * <p>
 * 默认每天 00:10（Asia/Shanghai）扫描生效中/已暂停且有效期已过的合约，
 * 置为 EXPIRED 并写一条变更留痕。多实例部署由 bory.scheduler.enabled 控制，
 * 仅调度节点执行；任务失败只记日志，不抛错污染调度器。
 * </p>
 *
 * @author bory
 */
@Component
public class PurchaseAgreementExpireScheduler
{
    private static final Logger log = LoggerFactory.getLogger(PurchaseAgreementExpireScheduler.class);

    @Autowired
    private IPurchaseAgreementService agreementService;

    @Value("${bory.scheduler.enabled:true}")
    private boolean schedulerEnabled;

    @Scheduled(cron = "${bory.purchase.agreement-expire-cron:0 10 0 * * ?}", zone = "Asia/Shanghai")
    public void expireOverdue()
    {
        if (!schedulerEnabled)
        {
            return;
        }
        try
        {
            int count = agreementService.expireOverdueAgreements();
            if (count > 0)
            {
                log.info("采购协议到期自动过期 {} 份", count);
            }
        }
        catch (Exception e)
        {
            log.warn("采购协议到期任务未完成（trigger=SCHEDULED）", e);
        }
    }
}
