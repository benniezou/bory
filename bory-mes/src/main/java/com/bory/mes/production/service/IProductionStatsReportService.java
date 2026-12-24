package com.bory.mes.production.service;

import java.time.LocalDate;
import com.bory.mes.production.domain.dto.MaterialConsumptionReport;
import com.bory.mes.production.domain.dto.ProductionExecutionReport;
import com.bory.mes.production.domain.dto.ProductionQualityReport;

/**
 * 生产统计报表服务（BORY-12-0182 首批三指标：完工合格率/报废率、工单执行达成率、
 * 物料消耗口径）。只读聚合，不建快照表、不写库；范式对齐采购统计
 * PurchaseStatsReportServiceImpl（Mapper 只读聚合 + 服务层合并/比率计算）。
 *
 * @author bory
 * @date 2026-12-13
 */
public interface IProductionStatsReportService
{
    /**
     * 完工合格率 / 报废率：报工按 report_time 归期（报工是合格/报废的唯一事实来源，
     * actual_end_time 现网大面积为空）；分母 = 合格 + 报废，分母 0 返回 null；
     * 工单完成数与报工合格数不一致的工单按期间与车间双维单列（0082 差异暴露）。
     *
     * @param beginDate      起始日期（含），必填
     * @param endDate        结束日期（含），必填且不早于起始日期
     * @param granularity    DAY / MONTH，缺省 MONTH
     * @param workshopSiteId 车间过滤（site.id，可空）
     */
    ProductionQualityReport qualityStats(LocalDate beginDate, LocalDate endDate,
            String granularity, Long workshopSiteId);

    /**
     * 工单执行达成率：按计划完工日归期；已作废（CANCELLED）、未下达（DRAFT）、
     * 无计划量（plan_qty ≤ 0）分别单列剔除，不入分母；数量达成率 = Σ完工 / Σ计划，
     * 订单达成率 = 已完工 / 分母工单，分母 0 返回 null。
     *
     * @param beginDate      计划完工日窗口起始（含），必填
     * @param endDate        计划完工日窗口结束（含），必填
     * @param granularity    DAY / MONTH，缺省 MONTH
     * @param workshopSiteId 车间过滤（可空）
     */
    ProductionExecutionReport executionAttainment(LocalDate beginDate, LocalDate endDate,
            String granularity, Long workshopSiteId);

    /**
     * 物料消耗口径：用料行按物料聚合需求/退料/实发与差额（未领数量口径），
     * 工单按 plan_end_date 落窗；关联不到未删除工单的用料行、无用料明细的工单
     * 分别单列计数，不静默丢。
     *
     * @param beginDate      计划完工日窗口起始（含），必填
     * @param endDate        计划完工日窗口结束（含），必填，窗口最长 366 天
     * @param workshopSiteId 车间过滤（可空）
     */
    MaterialConsumptionReport materialConsumption(LocalDate beginDate, LocalDate endDate,
            Long workshopSiteId);
}
