package com.bory.mes.production.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;

import com.bory.mes.production.domain.dto.EsopDashboardQueryDTO;
import com.bory.mes.production.domain.dto.EsopDashboardRows.CoverageRuleRow;
import com.bory.mes.production.domain.dto.EsopDashboardRows.DimExecRow;
import com.bory.mes.production.domain.dto.EsopDashboardRows.DimStepReqRow;
import com.bory.mes.production.domain.dto.EsopDashboardRows.ExecStatusCountRow;
import com.bory.mes.production.domain.dto.EsopDashboardRows.IssueEventRow;
import com.bory.mes.production.domain.dto.EsopDashboardRows.IssueSummaryRow;
import com.bory.mes.production.domain.dto.EsopDashboardRows.IssueTypeCountRow;
import com.bory.mes.production.domain.dto.EsopDashboardRows.RequiredStepRow;
import com.bory.mes.production.domain.dto.EsopDashboardRows.SafetyStepAggRow;
import com.bory.mes.production.domain.dto.EsopDashboardRows.ScenarioKeyRow;
import com.bory.mes.production.domain.dto.EsopDashboardRows.TrendDayRow;

/**
 * FE-08 追溯看板统计 Mapper（只读聚合，统一 XML 手写 count/group by）。
 * <p>
 * 模块纪律：仅查本模块 mes_esop_* 表（匹配/执行/步骤/异常/适用规则），绝不 JOIN sop_ 表——
 * SOP 侧数据（版本状态/安全关键标记）由服务层经 com.bory.common 的 SopContentQueryPort 只读端口获取。
 * BI03：所有执行口径以 (e.match_item_id is null or m.match_mode &lt;&gt; 'TEST') 排除模拟挂接执行
 * （match_mode 落点 mes_esop_match.match_mode，CHECK 三值 FORMAL/TEST/REPLAY）；补录行
 * （match_item_id NULL）视为正式执行计入，口径见各端点 caliberNote。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
public interface MesEsopDashboardMapper
{
    /** 执行状态计数（BI03 排除 TEST；BI04 ABORTED 单列，服务层不计完成） */
    List<ExecStatusCountRow> selectExecStatusCounts(@Param("q") EsopDashboardQueryDTO q);

    /** 发生异常的执行记录数（步骤 result FAIL/参数判定 FAIL，或挂有异常单；R_e/异常率分子） */
    Long countExceptionExecutions(@Param("q") EsopDashboardQueryDTO q);

    /** 必需步骤 R_s 聚合（分母=执行时快照 required_flag=1，BI05/V09，非当前 SOP 版本定义） */
    RequiredStepRow selectRequiredStepStats(@Param("q") EsopDashboardQueryDTO q);

    /** 按维度分组执行统计（q.dimension ∈ product/operation/equipment/mold/sopVersion；team 服务层短路不进 SQL） */
    List<DimExecRow> selectDimExecStats(@Param("q") EsopDashboardQueryDTO q);

    /** 按维度分组必需步骤统计（R_s） */
    List<DimStepReqRow> selectDimRequiredStepStats(@Param("q") EsopDashboardQueryDTO q);

    /** 按维度×冻结版本×步骤 聚合必需步骤执行情况（安全关键子集由服务层经端口裁剪后合成 R_c/R_m） */
    List<SafetyStepAggRow> selectSafetyStepAgg(@Param("q") EsopDashboardQueryDTO q);

    /** 按日趋势（时间轴=执行 start_time，BI01） */
    List<TrendDayRow> selectDailyTrend(@Param("q") EsopDashboardQueryDTO q);

    /** 未关闭异常数（时点指标：issue_status &lt;&gt; 'CLOSED'，响应带 asOfTime） */
    Long countUnclosedIssues(@Param("q") EsopDashboardQueryDTO q);

    /** 异常单汇总（总数/严重/阻断/待恢复/超期未闭/平均处理时长原料/时长分桶） */
    IssueSummaryRow selectIssueSummary(@Param("q") EsopDashboardQueryDTO q);

    /** 异常分类分布（一期载体仅 SOP 四类型；其余族走登记层引用无表 FE-G47） */
    List<IssueTypeCountRow> selectIssueTypeCounts(@Param("q") EsopDashboardQueryDTO q);

    /** 异常事件原始行（复发两步序输入；第一步幂等键去重、第二步六要素分组均在服务层） */
    List<IssueEventRow> selectIssueEvents(@Param("q") EsopDashboardQueryDTO q);

    /** 已配规则场景（ACTIVE 且 asOf 落在生效区间，左闭右开 J06），版本有效性经端口在服务层判 */
    List<CoverageRuleRow> selectCoverageActiveRules(@Param("q") EsopDashboardQueryDTO q);

    /** 冲突场景键（同一 SOP 多版本同时命中：VERSION_CONFLICT 候选落库行 J07） */
    List<ScenarioKeyRow> selectConflictScenarios(@Param("q") EsopDashboardQueryDTO q);

    /** 正式执行出现过的场景键（有执行但无生效规则命中→NOT_COVERED 候选，仅报表现状非应覆盖清单 J01） */
    List<ScenarioKeyRow> selectExecutedScenarios(@Param("q") EsopDashboardQueryDTO q);
}
