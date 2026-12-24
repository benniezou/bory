package com.bory.mes.production.mapper;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 生产统计报表取数（BORY-12-0182 首批三指标，只读，不写库）。
 * <p>
 * 全部查询按既有 MES 口径过滤软删（del_flag = '0'，参照 ProductionOrderMapper.xml、
 * ProductionOrderMaterialMapper.xml 现有写法）；periodFormat 由服务层白名单生成
 * （%Y-%m-%d / %Y-%m），不接受外部入参。
 *
 * @author bory
 * @date 2026-12-13
 */
@Mapper
public interface ProductionStatsMapper
{
    /** 报工合格/报废按 report_time 归期聚合；孤儿报工、车间不可归属、NULL 数量行单列计数 */
    List<Map<String, Object>> selectQualityByPeriod(@Param("beginDate") LocalDate beginDate,
            @Param("endExclusive") LocalDate endExclusive,
            @Param("periodFormat") String periodFormat,
            @Param("workshopSiteId") Long workshopSiteId);

    /** 报工合格/报废全窗口按工单车间聚合；车间 NULL 单独成行 */
    List<Map<String, Object>> selectQualityByWorkshop(@Param("beginDate") LocalDate beginDate,
            @Param("endExclusive") LocalDate endExclusive,
            @Param("workshopSiteId") Long workshopSiteId);

    /** 完成数 ≠ 报工合格数的工单明细（全历史报工口径），限窗口内有报工或有实际完工时间 */
    List<Map<String, Object>> selectCompletedDiffOrders(@Param("beginDate") LocalDate beginDate,
            @Param("endExclusive") LocalDate endExclusive,
            @Param("workshopSiteId") Long workshopSiteId);

    /** 工单执行达成率分桶按 plan_end_date 归期；作废/未下达/无计划量分列，NULL 归期单独成行 */
    List<Map<String, Object>> selectExecutionByPeriod(@Param("beginDate") LocalDate beginDate,
            @Param("endExclusive") LocalDate endExclusive,
            @Param("periodFormat") String periodFormat,
            @Param("workshopSiteId") Long workshopSiteId);

    /** 用料行按物料聚合（需求/退料/实发），限未删除工单且 plan_end_date 落窗口 */
    List<Map<String, Object>> selectMaterialConsumption(@Param("beginDate") LocalDate beginDate,
            @Param("endExclusive") LocalDate endExclusive,
            @Param("workshopSiteId") Long workshopSiteId);

    /** 应耗未发齐（required − issued + returned > 0）的缺料汇总，按物料聚合 */
    List<Map<String, Object>> selectMaterialShortage(@Param("beginDate") LocalDate beginDate,
            @Param("endExclusive") LocalDate endExclusive,
            @Param("workshopSiteId") Long workshopSiteId);

    /** 关联不到未删除工单的用料行数与需求量合计（孤儿行，不静默丢） */
    List<Map<String, Object>> selectOrphanMaterialRows();

    /** 窗口内分母口径工单（非作废非草稿、plan_qty>0）中无任何未删除用料行的工单数 */
    long selectOrderWithoutMaterialCount(@Param("beginDate") LocalDate beginDate,
            @Param("endExclusive") LocalDate endExclusive,
            @Param("workshopSiteId") Long workshopSiteId);

    /** 参与物料聚合的去重工单数（与 selectMaterialConsumption 同过滤口径） */
    long countConsumptionOrders(@Param("beginDate") LocalDate beginDate,
            @Param("endExclusive") LocalDate endExclusive,
            @Param("workshopSiteId") Long workshopSiteId);
}
