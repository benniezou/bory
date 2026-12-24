package com.bory.pmc.mrp.service;

import java.time.Duration;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.pmc.mrp.domain.MrpPlan;
import com.bory.pmc.mrp.domain.MrpPlanRun;
import com.bory.pmc.mrp.mapper.MrpPlanMapper;
import com.bory.pmc.mrp.mapper.MrpPlanRunMapper;
import com.bory.pmc.mrp.mapper.MrpRunLockMapper;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * MRP 残留批次回收事务服务：
 * 批次 CAS 置 FAILED、清空计划 running_run_id、释放全局闸门三步在同一事务内提交或回滚。
 */
@Component
public class MrpRunWatchdogTxService
{
    private static final String RUN_RUNNING = "RUNNING";

    private static final String RUN_FAILED = "FAILED";

    private static final String OPERATOR_SYSTEM = "system";

    /** 超过该分钟数仍未收尾视为残留（与任务扫描窗口保持一致） */
    private static final int STALE_MINUTES = 30;

    /** error_message 列宽 */
    private static final int ERROR_MESSAGE_LIMIT = 1000;

    private final MrpPlanRunMapper runMapper;

    private final MrpPlanMapper planMapper;

    private final MrpRunLockMapper runLockMapper;

    public MrpRunWatchdogTxService(MrpPlanRunMapper runMapper,
                                   MrpPlanMapper planMapper,
                                   MrpRunLockMapper runLockMapper)
    {
        this.runMapper = runMapper;
        this.planMapper = planMapper;
        this.runLockMapper = runLockMapper;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean recover(MrpPlanRun run)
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
        return true;
    }

    private String truncate(String message)
    {
        return message.length() <= ERROR_MESSAGE_LIMIT ? message : message.substring(0, ERROR_MESSAGE_LIMIT);
    }
}
