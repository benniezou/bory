package com.bory.pmc.task;

import com.bory.pmc.service.IPmcMonitorService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * PMC 计划跟踪定时任务（sys_job invoke_target = pmcMonitorTask.refreshSnapshot() / pmcMonitorTask.scanAlerts()）
 * <p>
 * 快照与预警拆成两个入口而不是一个：快照是「每日留档」，一天跑一次就够；
 * 预警要贴着生产节奏多次扫，两者频率不同。两者都做成幂等的（同日重跑覆盖当日快照、
 * 同键 OPEN 预警不重复生成），所以频率调高不会造出重复数据。
 * Bean 放在 bory-pmc，Quartz 按 bean 名反射调用，不引入编译依赖。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Component("pmcMonitorTask")
public class PmcMonitorTask
{
    private static final Logger log = LoggerFactory.getLogger(PmcMonitorTask.class);

    /** 定时动作的操作人标识，与人工点击「生成快照 / 扫描预警」区分 */
    private static final String OPERATOR = "system";

    @Autowired
    private IPmcMonitorService monitorService;

    /**
     * 当日执行快照：异常吞掉并记录，避免 Quartz 把任务置为 ERROR 后不再触发。
     */
    public void refreshSnapshot()
    {
        try
        {
            log.info("PMC 执行快照完成，写入 {} 行", monitorService.refreshDailySnapshot(OPERATOR));
        }
        catch (Exception e)
        {
            log.error("PMC 执行快照失败", e);
        }
    }

    /**
     * 预警扫描：只新增/刷新 OPEN 预警，不改任何业务数据。
     */
    public void scanAlerts()
    {
        try
        {
            log.info("PMC 预警扫描完成，新增 {} 条", monitorService.scanAlerts(OPERATOR));
        }
        catch (Exception e)
        {
            log.error("PMC 预警扫描失败", e);
        }
    }
}
