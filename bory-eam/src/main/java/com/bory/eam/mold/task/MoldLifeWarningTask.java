package com.bory.eam.mold.task;

import com.bory.eam.mold.domain.vo.WarningRefreshResult;
import com.bory.eam.mold.service.IMoldLifeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 模具寿命预警刷新（Quartz 任务 Bean：moldLifeWarningTask.refresh()）
 * <p>
 * 每小时 25 分由 sys_job 反射调用（design §9），concurrent=1 禁止并发；
 * {@code invoke_target} 是字符串反射，方法签名只能是无参。调度壳只做
 * 结果日志，异常全部吞掉，避免一次失败把 Quartz 任务打成 ERROR 后停摆。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@Component("moldLifeWarningTask")
public class MoldLifeWarningTask
{
    private static final Logger log = LoggerFactory.getLogger(MoldLifeWarningTask.class);

    @Autowired
    private IMoldLifeService moldLifeService;

    /**
     * 按类型阈值刷新 life_warning_level，并对超寿命但未锁定的
     * AVAILABLE/REPAIRING 模具兜底锁定；重复执行不产生重复状态日志。
     */
    public void refresh()
    {
        try
        {
            WarningRefreshResult result = moldLifeService.refreshWarningLevels();
            log.info("模具寿命预警刷新完成 scanned={} levelUpdated={} locked={}",
                    result.scanned(), result.levelUpdated(), result.locked());
        }
        catch (Exception e)
        {
            log.error("模具寿命预警刷新失败", e);
        }
    }
}
