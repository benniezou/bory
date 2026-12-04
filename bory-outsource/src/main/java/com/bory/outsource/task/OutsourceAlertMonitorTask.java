package com.bory.outsource.task;

import com.bory.outsource.service.IOutsourceAlertService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 委外异常预警巡检（Quartz 任务 Bean：outsourceAlertMonitorTask.monitor()）
 * <p>
 * 每日 08:00 由 sys_job 反射调用；{@code invoke_target} 是字符串反射，方法签名只能是无参。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Component("outsourceAlertMonitorTask")
public class OutsourceAlertMonitorTask
{
    private static final Logger log = LoggerFactory.getLogger(OutsourceAlertMonitorTask.class);

    @Autowired
    private IOutsourceAlertService alertService;

    /**
     * 巡检交付逾期/临近、缺料、超损、模具寿命五类预警并自动消警。
     */
    public void monitor()
    {
        try
        {
            alertService.monitor();
            log.info("委外异常预警巡检完成");
        }
        catch (Exception e)
        {
            // 入口吞异常记 log（与 AssetDepreciationTask 同风格），不让一次失败把 Quartz 任务打成 ERROR 后永久停摆
            log.error("委外异常预警巡检失败", e);
        }
    }
}
