package com.bory.pmc.mapper;

import java.util.List;
import java.util.Map;

import com.bory.pmc.domain.PmcMonitorSnapshot;
import com.bory.pmc.domain.vo.PmcMonitorOverviewVO;
import org.apache.ibatis.annotations.Mapper;

/**
 * PMC 监控切片跨表只读聚合 Mapper。
 * <p>
 * 对 pmc_schedule_task / production_order / pmc_kit_check(_line) / pmc_schedule_calendar
 * 一律只 SELECT，不写任何别人模块的业务表；MRP 结果（启用计划/最近成功批次/缺料汇总）
 * 走已有的 {@link PmcMrpReadMapper}，此处不重复。
 * </p>
 * <p>
 * 候选集用 Map 承载而不建 VO：这些行只喂给预警生成器做一次转换，字段口径
 * （延期天数、缺口比例、产能占用）都在本切片 javadoc 里锁定，建独立 VO 反而散落两层。
 * 快照聚合直接复用 {@link PmcMonitorSnapshot} 做载体（列别名与其属性一一对应）。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface PmcMonitorSourceMapper
{
    /**
     * 按车间（含无任务但有 PMC 工单的车间）一次聚合出快照全部统计项。
     * <p>
     * 口径（列注释即取值域）：
     * task_ordered = production_order_id 非空的排程任务；task_released = 状态 RELEASED/IN_PROGRESS；
     * task_completed = 状态 COMPLETED；task_delayed = 计划完工日已过（plan_end_date &lt; 今天）
     * 且状态不在 COMPLETED/CANCELLED；plan_qty = 未取消任务的 schedule_qty 合计；
     * order_shortage / completed_qty 只统计「已由排程任务建的工单」（PMC 口径），
     * 缺料判据 = material_reserve_status='PARTIAL' 或 kitting_shortage_count&gt;0
     * （现网该列实际只出现 UNRESERVED/RELEASED，'PARTIAL' 从未落过数，
     * kitting_shortage_count 是下达链路维护的可靠判据，两者取并集兜底）。
     * </p>
     */
    List<PmcMonitorSnapshot> selectSiteStats();

    /**
     * 排程任务状态漏斗（PENDING/ORDERED/RELEASED/IN_PROGRESS/COMPLETED/CANCELLED 全量计数）。
     */
    List<PmcMonitorOverviewVO.FunnelStat> selectTaskStatusFunnel();

    /**
     * 延期任务候选：plan_end_date 已过且未完结的排程任务，延期天数倒序。
     * 键：bizId/bizNo/materialId/materialCode/materialName/siteName/planEndDate/delayDays。
     */
    List<Map<String, Object>> selectDelayTaskRows();

    /**
     * 缺料工单候选：最近一次 COMPLETED 齐套检查中 line_status='SHORTAGE' 的行按工单聚合，
     * 物料快照取缺口最大的一行。键：bizId/bizNo/materialId/materialCode/materialName/
     * shortageLineCount/shortageQty/requiredQty。
     */
    List<Map<String, Object>> selectKitShortageOrderRows();

    /**
     * 产能超限候选：同 (车间, 计划完工日) 上未完结任务的排程量按 sequence_no 累计，
     * 取「越过当日标准产能的那一个任务」做代表行（每超限日产一条，天然去重到任务粒度）。
     * 键：bizId/bizNo/materialId/materialCode/materialName/siteId/siteName/loadDate/
     * capacityQty/cumQty/scheduleQty。
     */
    List<Map<String, Object>> selectCapacityOverloadRows();

    /**
     * 数量偏差候选：PMC 关联工单中 completed_qty 超过 plan_qty（超产）的行。
     * 键：bizId/bizNo/materialId/materialCode/materialName/baseUom/planQty/completedQty/overQty。
     */
    List<Map<String, Object>> selectQtyDeviationOrderRows();
}
