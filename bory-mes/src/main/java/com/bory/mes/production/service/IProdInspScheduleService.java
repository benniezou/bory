package com.bory.mes.production.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import com.bory.mes.production.domain.ProdInspPlan;

/**
 * 巡检排程引擎：按计划时间规则生成任务、刷新逾期标记
 * <p>
 * 由 Quartz（sys_job → prodInspScheduleTask.schedule()）每分钟触发一次，
 * 生成未来 {@link #SCHEDULE_HORIZON_HOURS} 小时内的任务；
 * 唯一防重键 {planId}_{yyyyMMddHHmm} 与唯一索引共同兜底并发重复生成。
 * 计划保存/启用时也调用 {@link #generateTasksForPlan} 立即补齐窗口任务。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
public interface IProdInspScheduleService
{
    /** 排程预生成窗口（小时） */
    int SCHEDULE_HORIZON_HOURS = 24;

    /**
     * 预览 [from, to] 窗口内的执行时间点（升序），不落库
     */
    List<LocalDateTime> previewScheduleTimes(ProdInspPlan plan, LocalDateTime from, LocalDateTime to);

    /**
     * 按计划生成 [from, to] 窗口内尚未生成的任务（含明细快照），返回新建任务数
     */
    int generateTasksForPlan(ProdInspPlan plan, LocalDateTime from, LocalDateTime to);

    /**
     * 把 deadline_at 已过且未完成的任务批量置为逾期，返回更新行数
     */
    int refreshOverdueFlags(LocalDateTime now);

    /**
     * 排程一轮：启用计划补齐窗口任务 + 回写计划排程时间 + 刷新逾期，返回统计
     */
    Map<String, Object> scheduleOnce();
}
