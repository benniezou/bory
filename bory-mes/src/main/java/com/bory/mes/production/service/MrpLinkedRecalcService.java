package com.bory.mes.production.service;

import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.mes.production.domain.MrpPlan;
import com.bory.mes.production.domain.MrpPlanRun;
import com.bory.mes.production.mapper.MrpPlanMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * MRP 联动重算调度器（工单事件 → afterCommit 异步补算）
 * <p>
 * 只在该事务提交后投递：事务回滚时需求/供应没变，重算没有意义；
 * 在事务内投递还会让异步线程读到未提交的数据（包内原实现踩过的坑）。
 * 任务由单线程池串行执行，与人工运算共用同一把「全局 RUNNING + running_run_id CAS」闸门，
 * 抢不到闸门时本轮直接失败落 FAILED 批次，不阻塞业务主流程。
 * 运算模式仍复用全量展开引擎，triggerSource / triggerBizNo / affectedItems 只做溯源留痕。
 * </p>
 *
 * @author bory
 * @date 2026-12-03
 */
@Service
public class MrpLinkedRecalcService
{
    private static final Logger log = LoggerFactory.getLogger(MrpLinkedRecalcService.class);

    /** 可运算的计划状态 */
    private static final String PLAN_ACTIVE = "ACTIVE";

    /** 系统触发的操作人标识 */
    private static final String OPERATOR_SYSTEM = "system";

    /** 触发方式：系统调度（与手动 MANUAL 区分） */
    private static final String RUN_TYPE_SCHEDULED = "SCHEDULED";

    /** 触发来源 */
    public static final String TRIGGER_MO_RELEASE = "MO_RELEASE";

    public static final String TRIGGER_MO_VOID = "MO_VOID";

    public static final String TRIGGER_MO_COMPLETE = "MO_COMPLETE";

    /** 当前事务是否已投递过重算：同一事务内多个工单事件只需一次全量补算 */
    private final ThreadLocal<Boolean> transactionSubmitted = new ThreadLocal<>();

    @Autowired
    private IMrpPlanService mrpPlanService;

    @Autowired
    private MrpPlanMapper planMapper;

    @Autowired
    @Qualifier("mrpExecutor")
    private TaskExecutor mrpExecutor;

    /**
     * 在当前事务提交后异步触发一次 MRP 重算。
     * <p>
     * 无事务上下文（如单元测试或已提交场景）时立即投递。
     * </p>
     *
     * @param triggerSource 触发来源（MO_RELEASE / MO_VOID / MO_COMPLETE）
     * @param bizNo         触发业务单号（工单号）
     * @param affectedItems 受影响物料编码（逗号分隔，可空）
     */
    public void triggerAfterCommit(String triggerSource, String bizNo, String affectedItems)
    {
        if (TransactionSynchronizationManager.isSynchronizationActive())
        {
            // 合单下推一次会连续下达多张工单，全量重算只需投递一次，避免队列堆积互相等闸门
            if (Boolean.TRUE.equals(transactionSubmitted.get()))
            {
                return;
            }
            transactionSubmitted.set(Boolean.TRUE);
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization()
            {
                @Override
                public void afterCommit()
                {
                    transactionSubmitted.remove();
                    submit(triggerSource, bizNo, affectedItems);
                }

                @Override
                public void afterCompletion(int status)
                {
                    // 回滚时不会进 afterCommit，这里兜底清理线程变量
                    transactionSubmitted.remove();
                }
            });
            return;
        }
        submit(triggerSource, bizNo, affectedItems);
    }

    private void submit(String triggerSource, String bizNo, String affectedItems)
    {
        mrpExecutor.execute(() -> runRecalc(triggerSource, bizNo, affectedItems));
    }

    private void runRecalc(String triggerSource, String bizNo, String affectedItems)
    {
        try
        {
            List<MrpPlan> plans = planMapper.selectList(new LambdaQueryWrapper<MrpPlan>()
                    .eq(MrpPlan::getStatus, PLAN_ACTIVE)
                    .orderByAsc(MrpPlan::getId)
                    .last("limit 1"));
            if (plans.isEmpty())
            {
                log.warn("MRP 联动重算跳过：没有 ACTIVE 计划，trigger={}, bizNo={}", triggerSource, bizNo);
                return;
            }
            MrpPlanRun run = mrpPlanService.runPlan(plans.get(0).getId(), OPERATOR_SYSTEM,
                    RUN_TYPE_SCHEDULED, triggerSource, bizNo, affectedItems);
            log.info("MRP 联动重算完成：trigger={}, bizNo={}, runNo={}, status={}",
                    triggerSource, bizNo, run.getRunNo(), run.getStatus());
        }
        catch (Exception e)
        {
            // 补算失败不能反向影响已提交的工单事务，只留日志待人工处理
            log.warn("MRP 联动重算失败：trigger={}, bizNo={}, err={}", triggerSource, bizNo, e.getMessage(), e);
        }
    }
}
