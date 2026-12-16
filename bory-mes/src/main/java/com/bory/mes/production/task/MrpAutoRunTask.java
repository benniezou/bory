package com.bory.mes.production.task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.mes.production.domain.MrpPlan;
import com.bory.mes.production.mapper.MrpPlanMapper;
import com.bory.mes.production.service.IMrpPlanService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * MRP 定时运算任务（sys_job invoke_target = mrpAutoRunTask.run()）
 * <p>
 * 只做「找到当前启用计划并按手动运算同一套编排跑一轮」：闸门占用、批次留痕、失败写 FAILED
 * 全部走 {@code IMrpPlanService.runPlan}，不绕过它直连引擎——否则会出现「跑了运算但没有批次」
 * 这种无法排查的状态。Bean 放在 bory-production，Quartz 侧按 bean 名反射调用，不引入编译依赖。
 * </p>
 * <p>
 * 计划停用、无启用计划、上一轮还在运算（running_run_id 非空）时直接跳过并记日志：
 * 定时任务不能把「没得算」当成失败，否则 Quartz 会把任务标记为异常停止后续触发。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Component("mrpAutoRunTask")
public class MrpAutoRunTask
{
    private static final Logger log = LoggerFactory.getLogger(MrpAutoRunTask.class);

    /** 定时运算的操作人标识：批次与流水上要和人工「立即运算」区分开 */
    private static final String OPERATOR = "system";

    /** 触发来源：定时调度（与手动 MANUAL、工单事件 MO_RELEASE / MO_VOID 并列） */
    private static final String TRIGGER_CRON = "CRON_SCHEDULE";

    @Autowired
    private MrpPlanMapper planMapper;

    @Autowired
    private IMrpPlanService mrpPlanService;

    /**
     * 运算入口：异常吞掉并记录，避免一次失败让 Quartz 之后不再触发本任务。
     */
    public void run()
    {
        MrpPlan plan = planMapper.selectOne(new LambdaQueryWrapper<MrpPlan>()
                .eq(MrpPlan::getStatus, "ACTIVE")
                .orderByAsc(MrpPlan::getId)
                .last("limit 1"));
        if (plan == null)
        {
            log.info("MRP 定时运算跳过：没有启用中的 MRP 计划");
            return;
        }
        if (plan.getRunningRunId() != null)
        {
            log.info("MRP 定时运算跳过：计划【{}】上一轮仍在运算中", plan.getPlanNo());
            return;
        }
        try
        {
            mrpPlanService.runPlan(plan.getId(), OPERATOR, "SCHEDULED", TRIGGER_CRON, null, null);
            log.info("MRP 定时运算完成：计划【{}】", plan.getPlanNo());
        }
        catch (Exception e)
        {
            log.error("MRP 定时运算失败：计划【" + plan.getPlanNo() + "】", e);
        }
    }
}
