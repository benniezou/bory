package com.bory.mes.production.service;

import com.bory.mes.production.domain.dto.EsopDashboardQueryDTO;
import com.bory.mes.production.domain.vo.EsopCoverageGapVO;
import com.bory.mes.production.domain.vo.EsopDashboardSummaryVO;
import com.bory.mes.production.domain.vo.EsopExecutionMetricsVO;
import com.bory.mes.production.domain.vo.EsopExecutionTrendVO;
import com.bory.mes.production.domain.vo.EsopIssueMetricsVO;

/**
 * FE-08 追溯看板统计服务（设计文档 §三～§六；防失真规则 BI01～BI10）。
 * <p>
 * 全部只读聚合：统计只查本模块 mes_esop_* 表（MesEsopDashboardMapper XML），SOP 侧
 * 版本状态/安全关键标记经 SopContentQueryPort 只读端口可选注入获取，端口缺席时相关指标
 * 降级为 null 并附口径说明，不臆算。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
public interface IEsopDashboardService
{
    /** 核心指标卡（BI03 排 TEST、BI04 ABORTED 不计完成、BI05 快照分母、J01 不出正式覆盖率） */
    EsopDashboardSummaryVO summary(EsopDashboardQueryDTO query);

    /** 四率同屏 R_s/R_e/R_c/R_m（R_c 与 R_m 必须同屏；team 维度 UNSUPPORTED FE-G74） */
    EsopExecutionMetricsVO executionMetrics(EsopDashboardQueryDTO query);

    /** 执行按日趋势（时间轴=执行发生时间，BI01） */
    EsopExecutionTrendVO executionTrend(EsopDashboardQueryDTO query);

    /** 异常七项 + 分类分布 + 时长分桶（复发=先幂等去重、再六要素分组，J05/FE-G73） */
    EsopIssueMetricsVO issueMetrics(EsopDashboardQueryDTO query);

    /** 覆盖缺口清单（产品×工序×设备，FE-G78；NOT_APPLICABLE 一期不产出 J08） */
    EsopCoverageGapVO coverageGaps(EsopDashboardQueryDTO query);
}
