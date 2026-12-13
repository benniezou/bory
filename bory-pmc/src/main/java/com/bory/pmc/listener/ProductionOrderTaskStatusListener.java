package com.bory.pmc.listener;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.bory.common.event.ProductionOrderStatusEvent;
import com.bory.pmc.domain.PmcScheduleTask;
import com.bory.pmc.domain.support.PmcScheduleExecRules;
import com.bory.pmc.mapper.PmcScheduleTaskMapper;

/**
 * 生产工单状态事件 → 排程任务状态回写监听器（BORY-12-0173 / Q094）。
 *
 * <p>MES 工单在 下达（DRAFT→RELEASED）/ 首次报工（RELEASED→IN_PROGRESS）/
 * 完工入库（→PARTIAL_COMPLETED、COMPLETED）/ 作废（→CANCELLED）/
 * 暂停恢复（RELEASED/IN_PROGRESS/PARTIAL_COMPLETED↔PAUSED）/ 关闭（→CLOSED）
 * 真实状态变更后，同事务同步发布 {@link ProductionOrderStatusEvent}；本监听器按
 * {@link PmcScheduleExecRules#deriveExecStatus} 的同一映射把
 * pmc_schedule_task.task_status 推进到对应字典值，使建单后不再停在 ORDERED。</p>
 *
 * <p>口径与 {@code BusinessDocumentPostedVoucherListener} 一致（审慎口径）：
 * 同事务、不捕获异常——回写失败则 MES 状态流转整体回滚，杜绝「工单已完工、
 * 排程任务还挂着 ORDERED」的静默不一致。</p>
 *
 * <p>幂等与零行为变化：更新条件带 {@code task_status <> 目标值}，重复投递/
 * 无变化时命中 0 行不报错；非排程建单的工单（MRP 下推、手工建单）在
 * pmc_schedule_task 无关联行，同样命中 0 行。mo_status 出现字典外值时派生为
 * null，不回写（未知态由只读派生看板单列呈现），避免把脏值固化进任务表。</p>
 *
 * <p>与只读派生聚合（{@code PmcScheduleExecServiceImpl}，同批次已落地）的关系：
 * 看板/漏斗继续以 production_order_id 联查的派生状态为准，本回写只收敛
 * task_status 旧口径（建单抢占、重排拒绝、变更单守卫所读的任务列状态），
 * 两者共用同一映射函数，不会分叉。</p>
 *
 * @author bory
 * @date 2026-12-13
 */
@Component
public class ProductionOrderTaskStatusListener
{
    private final PmcScheduleTaskMapper taskMapper;

    public ProductionOrderTaskStatusListener(PmcScheduleTaskMapper taskMapper)
    {
        this.taskMapper = taskMapper;
    }

    @EventListener
    public void onProductionOrderStatus(ProductionOrderStatusEvent event)
    {
        if (event == null || event.getProductionOrderId() == null
                || !StringUtils.hasText(event.getToMoStatus()))
        {
            return;
        }
        String derived = PmcScheduleExecRules.deriveExecStatus(
                event.getProductionOrderId(), event.getToMoStatus());
        if (derived == null)
        {
            // 字典外 mo_status：不发明状态码，也不把未知态写回任务表
            return;
        }
        taskMapper.update(null, new LambdaUpdateWrapper<PmcScheduleTask>()
                .eq(PmcScheduleTask::getProductionOrderId, event.getProductionOrderId())
                .ne(PmcScheduleTask::getTaskStatus, derived)
                .set(PmcScheduleTask::getTaskStatus, derived)
                .set(PmcScheduleTask::getUpdateBy,
                        StringUtils.hasText(event.getOperator()) ? event.getOperator() : "system"));
        // 命中 0 行属正常态（未关联排程任务 / 状态已一致），不视为异常
    }
}
