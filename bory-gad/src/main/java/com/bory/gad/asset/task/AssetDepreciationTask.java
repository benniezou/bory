package com.bory.gad.asset.task;

import java.time.YearMonth;

import com.bory.gad.asset.domain.AssetConstants;
import com.bory.gad.asset.service.IAssetDepreciationService;
import com.bory.common.exception.ServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 资产月度折旧计提（Quartz 任务 Bean：assetDepreciationTask.run()）
 * <p>
 * 每月 1 日 01:30 计提上一个自然月。期间由服务端自己算，不接受参数——
 * {@code invoke_target} 是字符串反射，方法签名只能是无参。
 * </p>
 * <p><b>job_id 恒为 NULL 是预期行为</b>：反射调用不传 job 上下文，批次来源靠
 * {@code trigger_source='SCHEDULED'} 区分。</p>
 *
 * @author bory
 * @date 2026-12-04
 */
@Component("assetDepreciationTask")
public class AssetDepreciationTask
{
    private static final Logger log = LoggerFactory.getLogger(AssetDepreciationTask.class);

    @Autowired
    private IAssetDepreciationService depreciationService;

    /**
     * 计提上一个自然月。
     */
    public void run()
    {
        String periodMonth = YearMonth.now(AssetConstants.BIZ_ZONE).minusMonths(1).toString();
        try
        {
            String batchNo = depreciationService.runScheduled(periodMonth);
            log.info("折旧定时计提完成：period={}, batchNo={}", periodMonth, batchNo);
        }
        catch (ServiceException e)
        {
            // 「本期已计提」「计提期间不合法」属于业务拒绝，不是故障：记 info 即可，不要让 Quartz 反复重试刷堆栈；
            // 其余 ServiceException（如页内资产缺失、批次被看门狗抢先冲销）是真实故障，按 error 留堆栈
            if (isBusinessSkip(e))
            {
                log.info("折旧定时计提跳过：period={}, reason={}", periodMonth, e.getMessage());
            }
            else
            {
                log.error("折旧定时计提失败：period={}", periodMonth, e);
            }
        }
        catch (Exception e)
        {
            // 入口吞异常记 log（spec §8，与 prodInspScheduleTask 同风格），不让一次失败把 Quartz 任务打成 ERROR 后永久停摆
            log.error("折旧定时计提失败：period={}", periodMonth, e);
        }
    }

    private static boolean isBusinessSkip(ServiceException e)
    {
        String message = e.getMessage();
        return message != null && (message.startsWith("本期已计提") || message.startsWith("计提期间"));
    }
}
