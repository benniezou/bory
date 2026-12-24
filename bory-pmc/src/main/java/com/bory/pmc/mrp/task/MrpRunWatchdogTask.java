package com.bory.pmc.mrp.task;

import java.time.LocalDateTime;
import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.pmc.mrp.domain.MrpPlanRun;
import com.bory.pmc.mrp.mapper.MrpPlanRunMapper;
import com.bory.pmc.mrp.service.MrpRunWatchdogTxService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * MRP 运行残留看门狗（Quartz 任务 Bean：mrpRunWatchdogTask.recoverStaleRuns()）
 * <p>
 * 进程崩溃/线程被杀会让批次永久停在 RUNNING，而全局闸门要求「无 RUNNING 批次」，
 * 不清理则后续所有运算（含联动重算）都会被「已有批次在执行」挡住。
 * 只处理开始时间超过阈值且仍为 RUNNING 的批次：更新带 status 条件做 CAS，
 * 避免把刚收尾成功的批次误改回 FAILED；释放计划闸门时带 running_run_id 条件，
 * 不会影响期间被其它批次占用的计划；全局闸门同样按 holder_run_id 条件释放。
 * </p>
 *
 * @author bory
 * @date 2026-12-03
 */
@Component("mrpRunWatchdogTask")
public class MrpRunWatchdogTask
{
    private static final Logger log = LoggerFactory.getLogger(MrpRunWatchdogTask.class);

    private static final String RUN_RUNNING = "RUNNING";

    /** 超过该分钟数仍未收尾视为残留（全量运算正常在秒级完成，30 分钟足够宽松） */
    private static final int STALE_MINUTES = 30;

    @Autowired
    private MrpPlanRunMapper runMapper;

    @Autowired
    private MrpRunWatchdogTxService watchdogTxService;

    /**
     * 扫描并回收超时未收尾的 RUNNING 批次，返回本次回收数量。
     */
    public int recoverStaleRuns()
    {
        LocalDateTime deadline = LocalDateTime.now().minusMinutes(STALE_MINUTES);
        List<MrpPlanRun> stale = runMapper.selectList(new LambdaQueryWrapper<MrpPlanRun>()
                .eq(MrpPlanRun::getStatus, RUN_RUNNING)
                .isNotNull(MrpPlanRun::getStartTime)
                .lt(MrpPlanRun::getStartTime, deadline));
        if (stale.isEmpty())
        {
            return 0;
        }
        int recovered = 0;
        for (MrpPlanRun run : stale)
        {
            try
            {
                // 经 Spring 代理进入事务服务：单条回收的三步写同事务提交或回滚
                if (watchdogTxService.recover(run))
                {
                    recovered++;
                    log.warn("MRP 残留批次已回收：planId={}, runId={}, runNo={}, startTime={}",
                            run.getPlanId(), run.getId(), run.getRunNo(), run.getStartTime());
                }
            }
            catch (Exception e)
            {
                // 单条回收失败不影响其它批次，下一轮再试
                log.warn("MRP 残留批次回收失败：runId={}, err={}", run.getId(), e.getMessage(), e);
            }
        }
        return recovered;
    }
}
