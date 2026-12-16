package com.bory.mes.production.task;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.mes.production.domain.MrpPlan;
import com.bory.mes.production.domain.MrpPlanRun;
import com.bory.mes.production.mapper.MrpPlanMapper;
import com.bory.mes.production.mapper.MrpPlanRunMapper;
import com.bory.mes.production.mapper.MrpRunLockMapper;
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

    private static final String RUN_FAILED = "FAILED";

    private static final String OPERATOR_SYSTEM = "system";

    /** 超过该分钟数仍未收尾视为残留（全量运算正常在秒级完成，30 分钟足够宽松） */
    private static final int STALE_MINUTES = 30;

    /** error_message 列宽 */
    private static final int ERROR_MESSAGE_LIMIT = 1000;

    @Autowired
    private MrpPlanRunMapper runMapper;

    @Autowired
    private MrpPlanMapper planMapper;

    @Autowired
    private MrpRunLockMapper runLockMapper;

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
                if (recover(run))
                {
                    recovered++;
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

    private boolean recover(MrpPlanRun run)
    {
        LocalDateTime now = LocalDateTime.now();
        long costMillis = Math.max(0L, Duration.between(run.getStartTime(), now).toMillis());
        String message = "看门狗：运算超过 " + STALE_MINUTES + " 分钟仍未收尾，已自动置为失败";
        int updated = runMapper.update(null, new LambdaUpdateWrapper<MrpPlanRun>()
                .eq(MrpPlanRun::getId, run.getId())
                .eq(MrpPlanRun::getStatus, RUN_RUNNING)
                .set(MrpPlanRun::getStatus, RUN_FAILED)
                .set(MrpPlanRun::getErrorMessage, truncate(message))
                .set(MrpPlanRun::getFinishTime, now)
                .set(MrpPlanRun::getCostMillis, costMillis)
                .set(MrpPlanRun::getUpdateBy, OPERATOR_SYSTEM));
        if (updated == 0)
        {
            // 已被正常收尾（SUCCESS/FAILED），看门狗不覆盖
            return false;
        }
        MrpPlan planPatch = new MrpPlan();
        planPatch.setUpdateBy(OPERATOR_SYSTEM);
        planMapper.update(planPatch, new LambdaUpdateWrapper<MrpPlan>()
                .eq(MrpPlan::getRunningRunId, run.getId())
                .set(MrpPlan::getRunningRunId, null));
        // 回收后同步释放全局闸门（条件释放，不会误清新持有者）
        runLockMapper.release(run.getId());
        log.warn("MRP 残留批次已回收：planId={}, runId={}, runNo={}, startTime={}",
                run.getPlanId(), run.getId(), run.getRunNo(), run.getStartTime());
        return true;
    }

    private String truncate(String message)
    {
        return message.length() <= ERROR_MESSAGE_LIMIT ? message : message.substring(0, ERROR_MESSAGE_LIMIT);
    }
}
