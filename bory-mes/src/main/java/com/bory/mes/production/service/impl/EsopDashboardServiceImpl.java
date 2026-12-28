package com.bory.mes.production.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import com.bory.common.esop.port.SopContentQueryPort;
import com.bory.common.esop.port.SopStepView;
import com.bory.common.esop.port.SopVersionView;
import com.bory.mes.production.domain.dto.EsopDashboardQueryDTO;
import com.bory.mes.production.domain.dto.EsopDashboardRows;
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
import com.bory.mes.production.domain.vo.EsopCoverageGapVO;
import com.bory.mes.production.domain.vo.EsopDashboardSummaryVO;
import com.bory.mes.production.domain.vo.EsopExecutionMetricsVO;
import com.bory.mes.production.domain.vo.EsopExecutionTrendVO;
import com.bory.mes.production.domain.vo.EsopIssueMetricsVO;
import com.bory.mes.production.mapper.MesEsopDashboardMapper;
import com.bory.mes.production.service.IEsopDashboardService;

/**
 * FE-08 追溯看板统计实现（纯聚合读，无事务写；既有 ESOP 读方法不带 @Transactional，此处同惯例）。
 * <p>
 * 关键口径决策（DDL 实况核对，详见交付报告）：
 * <ul>
 *   <li>BI03 排模拟：match_mode 落点在 mes_esop_match.match_mode（FORMAL/TEST/REPLAY），
 *       执行经 match_item 挂接；SQL 排除 TEST 挂接行，补录执行（match_item_id NULL）计正式；</li>
 *   <li>幂等去重键：uk_mes_esop_issue_same_source(execution_step_id, issue_type, open_flag)，
 *       统计第一步取 (execution_step_id, issue_type)（无步骤挂接每单自成一事件）；</li>
 *   <li>severity 枚举：LOW/MEDIUM/HIGH/CRITICAL（默认 HIGH，FE-06 §二 SOP 类默认高；CHECK 未锁死但服务校验四值），
 *       seriousCount=HIGH+CRITICAL；</li>
 *   <li>安全关键步骤识别：mes_esop_execution_step 只有 required_flag（confirm/evidence/safety
 *       三者派生合并，无独立 safety 列），故安全关键子集经 SopContentQueryPort 按执行冻结的
 *       sop_version_id 取当时版本步骤定义判定——版本行不可变，与 BI05「按当时快照」一致；
 *       端口缺席时 R_c/R_m 返回 null 并声明，不臆算。</li>
 * </ul>
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@Service
public class EsopDashboardServiceImpl implements IEsopDashboardService
{
    /** J01/FE-G69：无批准应覆盖清单，一期只出该口径（响应固定值） */
    static final String COVERAGE_CALIBER = "CONFIGURED_SCENARIOS_ONLY";
    /** 超期未闭 SLA 无权威载体，一期临时边界（小时），与时长分桶 >3d 边界一致 */
    static final long DEFAULT_OVERDUE_HOURS = 72L;

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final MesEsopDashboardMapper dashboardMapper;
    private final ObjectProvider<SopContentQueryPort> sopPortProvider;

    public EsopDashboardServiceImpl(MesEsopDashboardMapper dashboardMapper,
            ObjectProvider<SopContentQueryPort> sopPortProvider)
    {
        this.dashboardMapper = dashboardMapper;
        this.sopPortProvider = sopPortProvider;
    }

    // ------------------------------------------------------------------
    // 1. summary
    // ------------------------------------------------------------------

    @Override
    public EsopDashboardSummaryVO summary(EsopDashboardQueryDTO query)
    {
        EsopDashboardQueryDTO q = prepare(query);
        EsopDashboardSummaryVO vo = new EsopDashboardSummaryVO();
        vo.setAsOfTime(q.getAsOf());
        vo.setStatAxisNote("统计时间轴=执行发生时间（mes_esop_execution.start_time，BI01）；"
                + "未关闭异常与覆盖为 asOfTime 时点指标");
        vo.setCaliberNote("可统计执行=时间窗内正式 ESOP 执行全部状态行（BI02 分母不排除异常/终止）；"
                + "completionRate 分子仅 COMPLETED，ABORTED 计入分母不计入分子（BI04）；"
                + "match_mode=TEST 的模拟挂接执行不入任何指标（BI03），补录执行（match_item_id 空）视为正式");

        long completed = 0;
        long aborted = 0;
        long inProgress = 0;
        long suspended = 0;
        for (ExecStatusCountRow row : nz(dashboardMapper.selectExecStatusCounts(q)))
        {
            long c = nvl(row.getCnt());
            switch (row.getStatusCode() == null ? "" : row.getStatusCode())
            {
                case "COMPLETED" -> completed += c;
                case "ABORTED" -> aborted += c;
                case "IN_PROGRESS" -> inProgress += c;
                case "SUSPENDED" -> suspended += c;
                default -> { }
            }
        }
        long total = completed + aborted + inProgress + suspended;
        vo.setExecutionCount(total);
        vo.setCompletedExecutionCount(completed);
        vo.setAbortedExecutionCount(aborted);
        vo.setInProgressExecutionCount(inProgress);
        vo.setSuspendedExecutionCount(suspended);
        vo.setCompletionRate(pct(completed, total));

        Long exceptionExec = dashboardMapper.countExceptionExecutions(q);
        vo.setExceptionExecutionCount(nvl(exceptionExec));
        vo.setExceptionRate(pct(nvl(exceptionExec), total));

        RequiredStepRow req = dashboardMapper.selectRequiredStepStats(q);
        long reqTotal = req == null ? 0L : nvl(req.getRequiredTotal());
        long reqDone = req == null ? 0L : nvl(req.getRequiredDone());
        vo.setRequiredStepTotal(reqTotal);
        vo.setRequiredStepDone(reqDone);
        vo.setRequiredStepCompletionRate(pct(reqDone, reqTotal));

        vo.setUnclosedIssueCount(nvl(dashboardMapper.countUnclosedIssues(q)));

        CoverageBuild cov = buildCoverage(q);
        vo.setConfiguredScenarioCount(cov.configuredScenarioCount);
        vo.setCoveredScenarioCount(cov.coveredScenarioCount);
        vo.setConfiguredScenarioCoverage(pct(cov.coveredScenarioCount, cov.configuredScenarioCount));
        vo.setCoverageCaliber(COVERAGE_CALIBER);
        vo.setCoverageLimitationNote("一期无已批准应覆盖清单（J01/FE-G69），不提供正式覆盖率；"
                + "本字段分母仅含已配 ACTIVE 规则的 产品×工序×设备 场景（有效判定只看 SOP 版本状态与生效区间，J06），"
                + "不含未配规则的生产场景");
        vo.setUnsupportedFilterNotes(unsupportedFilterNotes(q));
        vo.getNotes().addAll(cov.notes);
        return vo;
    }

    // ------------------------------------------------------------------
    // 2. execution metrics（四率同屏）
    // ------------------------------------------------------------------

    @Override
    public EsopExecutionMetricsVO executionMetrics(EsopDashboardQueryDTO query)
    {
        EsopDashboardQueryDTO q = prepare(query);
        String dim = q.getDimension() == null || q.getDimension().isBlank() ? "product"
                : q.getDimension().trim();
        EsopExecutionMetricsVO vo = new EsopExecutionMetricsVO();
        vo.setDimension(dim);
        vo.setAsOfTime(q.getAsOf());
        vo.setStatAxisNote("统计时间轴=执行发生时间（mes_esop_execution.start_time，BI01）");
        vo.setCaliberNote("R_e 分母=正式执行（TEST 排除 BI03）；R_s 分母=执行时快照 required_flag=1 步骤"
                + "（BI05/V09，非当前 SOP 版本定义）；sopVersion 维度按执行记录冻结 sop_version_id 归属");

        // FE-G74：班组主数据无权威表——一期灰显 UNSUPPORTED，不臆算、不发 SQL
        if ("team".equalsIgnoreCase(dim))
        {
            vo.setDimensionSupported(Boolean.FALSE);
            vo.setDimensionUnsupportedReason("班组主数据落点无权威表（FE-G74），一期不支持班组维度，灰显处理");
            return vo;
        }
        if (!Set.of("product", "operation", "equipment", "mold", "sopVersion").contains(dim))
        {
            vo.setDimensionSupported(Boolean.FALSE);
            vo.setDimensionUnsupportedReason("不支持的维度: " + dim
                    + "（可选 product/operation/equipment/mold/sopVersion/team）");
            return vo;
        }
        vo.setDimensionSupported(Boolean.TRUE);
        q.setDimension(dim);

        List<DimExecRow> execRows = nz(dashboardMapper.selectDimExecStats(q));
        Map<String, DimStepReqRow> stepReq = new HashMap<>();
        for (DimStepReqRow r : nz(dashboardMapper.selectDimRequiredStepStats(q)))
        {
            stepReq.put(normDim(r.getDimValue()), r);
        }

        // 安全关键子集判定（端口按执行冻结版本取当时步骤定义；required_flag 不含独立 safety 列）
        SopContentQueryPort port = sopPortProvider.getIfAvailable();
        Map<Long, Set<Long>> safetyStepsByVersion = new HashMap<>();
        Map<String, long[]> safetyByDim = new HashMap<>();
        boolean anySafetyUndecidable = false;
        if (port != null)
        {
            for (SafetyStepAggRow r : nz(dashboardMapper.selectSafetyStepAgg(q)))
            {
                Set<Long> safetyStepIds = safetyStepsByVersion.computeIfAbsent(
                        r.getSopVersionId() == null ? -1L : r.getSopVersionId(),
                        vid -> safetyStepIds(port, vid));
                if (safetyStepIds == null)
                {
                    anySafetyUndecidable = true;
                    continue;
                }
                if (r.getSopStepId() == null || !safetyStepIds.contains(r.getSopStepId()))
                {
                    continue;
                }
                long[] acc = safetyByDim.computeIfAbsent(normDim(r.getDimValue()), k -> new long[3]);
                acc[0] += nvl(r.getExecutedCount());
                acc[1] += nvl(r.getAbnormalCount());
                acc[2] += nvl(r.getNotExecutedCount());
            }
        }

        for (DimExecRow e : execRows)
        {
            EsopExecutionMetricsVO.MetricRow row = new EsopExecutionMetricsVO.MetricRow();
            String dimValue = normDim(e.getDimValue());
            row.setDimValue(dimValue);
            long execCount = nvl(e.getExecCount());
            row.setExecutionCount(execCount);
            row.setCompletedCount(nvl(e.getCompletedCount()));
            row.setExceptionExecutionCount(nvl(e.getExceptionCount()));
            row.setExceptionRate(pct(nvl(e.getExceptionCount()), execCount));

            DimStepReqRow sr = stepReq.get(dimValue);
            long reqTotal = sr == null ? 0L : nvl(sr.getRequiredTotal());
            long reqDone = sr == null ? 0L : nvl(sr.getRequiredDone());
            row.setRequiredStepTotal(reqTotal);
            row.setRequiredStepDone(reqDone);
            row.setRequiredStepCompletionRate(pct(reqDone, reqTotal));

            long[] safety = safetyByDim.get(dimValue);
            if (port == null)
            {
                row.setSafetyJudgable(Boolean.FALSE);
            }
            else
            {
                row.setSafetyJudgable(Boolean.TRUE);
                long executed = safety == null ? 0L : safety[0];
                long abnormal = safety == null ? 0L : safety[1];
                long notExecuted = safety == null ? 0L : safety[2];
                row.setSafetyExecutedSteps(executed);
                row.setSafetyAbnormalSteps(abnormal);
                row.setSafetyNotExecutedSteps(notExecuted);
                row.setSafetyPlannedSteps(executed + notExecuted);
                row.setSafetyCriticalAbnormalRate(pct(abnormal, executed));
                row.setSafetyCriticalMissRate(pct(notExecuted, executed + notExecuted));
            }
            vo.getRows().add(row);
        }
        if (port == null)
        {
            vo.getNotes().add("SOP 只读端口未装配：安全关键步骤无法识别，R_c/R_m 返回 null（J03 要求两者同屏，"
                    + "缺失时必须灰显并标注原因，不得只出 R_c 或只出 R_m）");
        }
        else if (anySafetyUndecidable)
        {
            vo.getNotes().add("存在冻结版本在 SOP 侧悬空/不可读：其步骤不计入 R_c/R_m 分母（fail-closed 不臆算）");
        }
        return vo;
    }

    // ------------------------------------------------------------------
    // 3. trend
    // ------------------------------------------------------------------

    @Override
    public EsopExecutionTrendVO executionTrend(EsopDashboardQueryDTO query)
    {
        EsopDashboardQueryDTO q = prepare(query);
        EsopExecutionTrendVO vo = new EsopExecutionTrendVO();
        vo.setDateFrom(q.getDateFrom());
        vo.setDateTo(q.getDateTo());
        vo.setStatAxisNote("按日粒度的时间轴=执行发生时间（mes_esop_execution.start_time 的日期，BI01；"
                + "非报工时间/关闭时间）");
        vo.setCaliberNote("completedCount=COMPLETED（ABORTED 不计完成，BI04）；exceptionCount=步骤 FAIL/"
                + "参数 FAIL/挂异常单的执行数；TEST 模拟挂接已排除（BI03）");
        for (TrendDayRow r : nz(dashboardMapper.selectDailyTrend(q)))
        {
            EsopExecutionTrendVO.TrendDay day = new EsopExecutionTrendVO.TrendDay();
            day.setStatDate(r.getStatDate());
            day.setExecutionCount(nvl(r.getExecutionCount()));
            day.setCompletedCount(nvl(r.getCompletedCount()));
            day.setExceptionCount(nvl(r.getExceptionCount()));
            vo.getDays().add(day);
        }
        return vo;
    }

    // ------------------------------------------------------------------
    // 4. issue metrics（复发两步序）
    // ------------------------------------------------------------------

    @Override
    public EsopIssueMetricsVO issueMetrics(EsopDashboardQueryDTO query)
    {
        EsopDashboardQueryDTO q = prepare(query);
        EsopIssueMetricsVO vo = new EsopIssueMetricsVO();
        vo.setAsOfTime(q.getAsOf());
        vo.setStatAxisNote("统计时间轴=异常上报发生时间（mes_esop_issue.create_time，BI01）");

        IssueSummaryRow sum = dashboardMapper.selectIssueSummary(q);
        vo.setIssueTotal(sum == null ? 0L : nvl(sum.getIssueTotal()));
        vo.setSeriousCount(sum == null ? 0L : nvl(sum.getSeriousCount()));
        vo.setBlockCount(sum == null ? 0L : nvl(sum.getBlockCount()));
        vo.setPendingResumeCount(sum == null ? 0L : nvl(sum.getPendingResumeCount()));
        vo.setOverdueUnclosedCount(sum == null ? 0L : nvl(sum.getOverdueUnclosedCount()));
        vo.setOverdueHoursUsed(q.getOverdueHours());
        vo.setOverdueCaliberNote("处理时限 SLA 无权威载体（DDL/种子无时限配置表），一期以 "
                + q.getOverdueHours() + "h 临时边界判超期（与时长分桶 >3d 边界一致），口径待业务确认（BI07 版本化前置）");
        vo.setResumeCount(null);
        vo.setResumeCaliberNote("恢复动作无独立事件载体（FE-G49：恢复确认记录无表，阻断解除亦无结构化状态列），"
                + "一期 resumeCount 不产出（恒 null），以 pendingResumeCount（子态 PENDING_RESUME 现存单数）作现状代理");

        long handledCount = sum == null ? 0L : nvl(sum.getHandledCount());
        long totalSeconds = sum == null ? 0L : nvl(sum.getTotalHandleSeconds());
        vo.setAvgHandleHours(handledCount == 0 ? null : BigDecimal.valueOf(totalSeconds)
                .divide(BigDecimal.valueOf(3600L), 2, RoundingMode.HALF_UP));
        vo.setAvgHandleHoursSampleCount(handledCount);
        vo.setAvgHandleHoursNote("样本=handled_time 非空的异常单，时长=handled_time-create_time（小时）；"
                + "取数时刻 " + q.getAsOf() + "；未处理单不进均值（§五规则①：均值须与严重度/样本量同屏）");

        // ===== 复发识别两步序（J05/FE-G73）：第一步与第二步方法独立，绝不可合并成一个判重 =====
        List<IssueEventRow> rawEvents = nz(dashboardMapper.selectIssueEvents(q));
        List<IssueEventRow> deduped = dedupByIssueIdempotentKey(rawEvents);
        vo.setRecurrenceCount(countRecurrencesBySixFactors(deduped));
        vo.setDedupCaliberNote("第一步（幂等去重）：键=(execution_step_id, issue_type)——对齐 uk_mes_esop_issue_same_source"
                + " 与 EsopIssueServiceImpl.register 同源拒绝逻辑；同键多行=同一事件重复上报，只计一次；"
                + "无步骤挂接的单每单自成一事件");
        vo.setRecurrenceCaliberNote("第二步（复发识别）：去重后事件按 产品+工序+设备+模具+异常分类+原因 六要素分组"
                + "（产品/设备/模具经 步骤→执行→match 上下文快照取得，缺挂接以空值参与分组并计入缺口说明），"
                + "组内事件数>1 记复发；复发计数=满足条件的组数。与第一步幂等去重为先后两步、互不替代");

        for (IssueTypeCountRow t : nz(dashboardMapper.selectIssueTypeCounts(q)))
        {
            EsopIssueMetricsVO.TypeCount tc = new EsopIssueMetricsVO.TypeCount();
            tc.setIssueType(t.getIssueType());
            tc.setCnt(nvl(t.getCnt()));
            vo.getCategoryDistribution().add(tc);
        }
        EsopIssueMetricsVO.DurationDistribution dist = new EsopIssueMetricsVO.DurationDistribution();
        dist.setBucket0To4h(sum == null ? 0L : nvl(sum.getBucket0To4h()));
        dist.setBucket4To24h(sum == null ? 0L : nvl(sum.getBucket4To24h()));
        dist.setBucket1To3d(sum == null ? 0L : nvl(sum.getBucket1To3d()));
        dist.setBucketOver3d(sum == null ? 0L : nvl(sum.getBucketOver3d()));
        dist.setCaliberNote("桶边界 0-4h/4-24h/1-3d/>3d（文档模拟分桶，DDL 无 SLA 依据，边界即此四段）；"
                + "样本=handled_time 非空单，时长=handled_time-create_time");
        vo.setHandleDurationDistribution(dist);

        vo.getNotes().add("一期异常分类分布载体仅 mes_esop_issue 四类型（SOP 族）；参数/安全/模具/设备族"
                + "走登记层引用、无本模块表（FE-G47 两层结构），不并入本分布");
        return vo;
    }

    /**
     * 第一步：按幂等键 (execution_step_id, issue_type) 幂等去重——同一事件重复上报只保留最早一条。
     * 该方法只做去重，不做复发判定；复发判定在第二步（输入即本方法输出）。
     */
    List<IssueEventRow> dedupByIssueIdempotentKey(List<IssueEventRow> events)
    {
        Map<String, IssueEventRow> firstByKey = new LinkedHashMap<>();
        for (IssueEventRow e : events)
        {
            String key = e.getExecutionStepId() != null
                    ? "S" + e.getExecutionStepId() + "#" + e.getIssueType()
                    : "I" + e.getIssueId();
            firstByKey.putIfAbsent(key, e);
        }
        return new ArrayList<>(firstByKey.values());
    }

    /**
     * 第二步：复发识别——对第一步去重后的事件按六要素（产品+工序+设备+模具+异常分类+原因）分组，
     * 组内事件数 &gt;1 记复发（复发计数=组数）。绝不复用第一步键，也不与第一步合并。
     */
    long countRecurrencesBySixFactors(List<IssueEventRow> dedupedEvents)
    {
        Map<String, Long> groupCounts = new LinkedHashMap<>();
        for (IssueEventRow e : dedupedEvents)
        {
            groupCounts.merge(sixFactorKey(e), 1L, Long::sum);
        }
        return groupCounts.values().stream().filter(c -> c > 1).count();
    }

    private static String sixFactorKey(IssueEventRow e)
    {
        return (e.getProductId() == null ? "*" : "P" + e.getProductId()) + "|"
                + (e.getOperationSeq() == null ? "*" : "O" + e.getOperationSeq()) + "|"
                + (blankToStar(e.getEquipmentCode(), "E")) + "|"
                + (e.getMoldId() == null ? "*" : "M" + e.getMoldId()) + "|"
                + (blankToStar(e.getIssueType(), "T")) + "|"
                + normText(e.getRootCause());
    }

    // ------------------------------------------------------------------
    // 5. coverage gaps
    // ------------------------------------------------------------------

    @Override
    public EsopCoverageGapVO coverageGaps(EsopDashboardQueryDTO query)
    {
        EsopDashboardQueryDTO q = prepare(query);
        CoverageBuild cov = buildCoverage(q);
        int pageNum = q.getPageNum() == null || q.getPageNum() < 1 ? 1 : q.getPageNum();
        int pageSize = q.getPageSize() == null || q.getPageSize() < 1 ? 20 : Math.min(q.getPageSize(), 100);

        List<EsopCoverageGapVO.GapRow> all = new ArrayList<>(cov.rows);
        all.sort(Comparator.comparing(EsopCoverageGapVO.GapRow::getCoverageStatus,
                        Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(r -> r.getProductId() == null ? "" : r.getProductId().toString())
                .thenComparing(r -> String.valueOf(r.getOperationSeq()))
                .thenComparing(r -> String.valueOf(r.getEquipmentCode())));
        int from = Math.min((pageNum - 1) * pageSize, all.size());
        int to = Math.min(from + pageSize, all.size());

        EsopCoverageGapVO vo = new EsopCoverageGapVO();
        vo.setTotal((long) all.size());
        vo.setPageNum(pageNum);
        vo.setPageSize(pageSize);
        vo.setAsOfTime(q.getAsOf());
        vo.setRows(new ArrayList<>(all.subList(from, to)));
        vo.setCaliberNote("场景粒度上限=产品×工序×设备（FE-G78 一期，路线灰显 J02、模具/工位不入本粒度）；"
                + "分母为已配规则场景∪正式执行出现场景（有执行无规则→NOT_COVERED 现状行），"
                + "非批准应覆盖清单（J01/FE-G69），故本清单≠正式覆盖率");
        vo.setNotApplicableNote("NOT_APPLICABLE 一期不产出：无正式「不适用」配置依据载体（J08），"
                + "不得为提高覆盖率随意排除场景");
        vo.getNotes().addAll(cov.notes);
        return vo;
    }

    // ------------------------------------------------------------------
    // 覆盖场景合成（summary 与 coverage 共用）
    // ------------------------------------------------------------------

    /** 覆盖构建中间结果 */
    private static final class CoverageBuild
    {
        private final List<EsopCoverageGapVO.GapRow> rows = new ArrayList<>();
        private long configuredScenarioCount;
        private long coveredScenarioCount;
        private final List<String> notes = new ArrayList<>();
    }

    private CoverageBuild buildCoverage(EsopDashboardQueryDTO q)
    {
        CoverageBuild build = new CoverageBuild();
        List<CoverageRuleRow> rules = nz(dashboardMapper.selectCoverageActiveRules(q));
        Set<String> conflictKeys = new HashSet<>();
        for (ScenarioKeyRow c : nz(dashboardMapper.selectConflictScenarios(q)))
        {
            conflictKeys.add(scenarioKey(c));
        }
        SopContentQueryPort port = sopPortProvider.getIfAvailable();
        if (port == null)
        {
            build.notes.add("SOP 只读端口未装配：版本有效性（J06 只看状态与生效区间）不可判定，"
                    + "已配规则场景状态降级为不可判（coverageStatus=null），不臆算");
        }

        Map<String, ScenarioAcc> scenarios = new LinkedHashMap<>();
        Map<Long, SopVersionView> versionCache = new HashMap<>();
        for (CoverageRuleRow r : rules)
        {
            String key = scenarioKey(r.getProductId(), r.getOperationSeq(), r.getEquipmentCode());
            ScenarioAcc acc = scenarios.computeIfAbsent(key, k -> new ScenarioAcc(r));
            acc.ruleCount++;
            if (r.getSopId() != null && !acc.sopIds.contains(r.getSopId()))
            {
                acc.sopIds.add(r.getSopId());
            }
            Boolean effective = judgeRuleEffective(port, versionCache, r, q.getAsOf());
            if (Boolean.TRUE.equals(effective))
            {
                acc.effectiveRuleCount++;
            }
            else if (effective == null)
            {
                acc.undecidable = true;
            }
        }

        // 正式执行出现过的场景：无规则命中 → NOT_COVERED 现状行（FE-G78 同粒度）
        for (ScenarioKeyRow s : nz(dashboardMapper.selectExecutedScenarios(q)))
        {
            String key = scenarioKey(s);
            scenarios.computeIfAbsent(key, k -> new ScenarioAcc(s));
        }

        for (ScenarioAcc acc : scenarios.values())
        {
            EsopCoverageGapVO.GapRow row = new EsopCoverageGapVO.GapRow();
            row.setProductId(acc.productId);
            row.setOperationSeq(acc.operationSeq);
            row.setEquipmentCode(acc.equipmentCode);
            row.setRuleCount(acc.ruleCount);
            row.setEffectiveRuleCount(acc.effectiveRuleCount);
            row.setSopIds(acc.sopIds);
            String key = scenarioKey(acc.productId, acc.operationSeq, acc.equipmentCode);
            if (acc.ruleCount > 0)
            {
                build.configuredScenarioCount++;
            }
            if (conflictKeys.contains(key))
            {
                row.setCoverageStatus("CONFLICT");
                row.setNote("同一 SOP 多版本同时命中（VERSION_CONFLICT 落库行，J07/M13 OBSERVE 不阻断）");
            }
            else if (acc.ruleCount == 0)
            {
                row.setCoverageStatus("NOT_COVERED");
                row.setNote("正式执行出现过该场景但无 ACTIVE 且在区间内的规则命中（现状口径，非应覆盖清单缺口 J01）");
            }
            else if (acc.undecidable && acc.effectiveRuleCount == 0)
            {
                row.setCoverageStatus(null);
                row.setNote("版本有效性不可判定（SOP 端口缺席/版本悬空），不产出覆盖状态");
            }
            else if (acc.effectiveRuleCount == acc.ruleCount)
            {
                row.setCoverageStatus("COVERED");
                build.coveredScenarioCount++;
            }
            else if (acc.effectiveRuleCount > 0)
            {
                row.setCoverageStatus("PARTIAL");
            }
            else
            {
                row.setCoverageStatus("INVALID");
                row.setNote("有 SOP 但版本非 EFFECTIVE 或不在生效区间（J06 只看版本状态与区间，不看主档）");
            }
            build.rows.add(row);
        }
        return build;
    }

    /** 规则命中的版本有效性：绑定版本→findVersion（不可变版本行，与 BI05 快照口径一致）；跟随当前→findCurrentEffectiveVersion */
    private static Boolean judgeRuleEffective(SopContentQueryPort port, Map<Long, SopVersionView> cache,
            CoverageRuleRow r, LocalDateTime asOf)
    {
        if (port == null)
        {
            return null;
        }
        if (r.getSopVersionId() != null)
        {
            SopVersionView v = cache.computeIfAbsent(r.getSopVersionId(), port::findVersion);
            if (v == null)
            {
                return null;
            }
            boolean inInterval = "EFFECTIVE".equals(v.getVersionStatus())
                    && (v.getEffectiveTime() == null || !asOf.isBefore(v.getEffectiveTime()))
                    && (v.getExpireTime() == null || asOf.isBefore(v.getExpireTime()));
            return inInterval;
        }
        return port.findCurrentEffectiveVersion(r.getSopId(), asOf) != null;
    }

    /** 冻结版本的步骤 id→安全关键集合（版本行不可变，端口按 sop_version_id 取当时定义）；null=不可判 */
    private Set<Long> safetyStepIds(SopContentQueryPort port, Long sopVersionId)
    {
        if (sopVersionId == null || sopVersionId < 0L)
        {
            return null;
        }
        SopVersionView version = port.findVersion(sopVersionId);
        if (version == null)
        {
            return null;
        }
        Set<Long> ids = new HashSet<>();
        if (version.getSteps() != null)
        {
            for (SopStepView sv : version.getSteps())
            {
                if (sv.getStepId() != null && sv.getSafetyCriticalFlag() != null
                        && sv.getSafetyCriticalFlag() == 1)
                {
                    ids.add(sv.getStepId());
                }
            }
        }
        return ids;
    }

    // ------------------------------------------------------------------
    // 公共小件
    // ------------------------------------------------------------------

    /** 场景键（产品×工序×设备，null=ANY 通配段占位） */
    private static String scenarioKey(ScenarioKeyRow r)
    {
        return EsopDashboardRows.scenarioKey(r.getProductId(), r.getOperationSeq(), r.getEquipmentCode());
    }

    private static String scenarioKey(Long productId, Integer operationSeq, String equipmentCode)
    {
        return EsopDashboardRows.scenarioKey(productId, operationSeq, equipmentCode);
    }

    /** 场景累计（内部） */
    private static final class ScenarioAcc
    {
        private final Long productId;
        private final Integer operationSeq;
        private final String equipmentCode;
        private long ruleCount;
        private long effectiveRuleCount;
        private boolean undecidable;
        private final List<Long> sopIds = new ArrayList<>();

        private ScenarioAcc(CoverageRuleRow r)
        {
            this.productId = r.getProductId();
            this.operationSeq = r.getOperationSeq();
            this.equipmentCode = r.getEquipmentCode();
        }

        private ScenarioAcc(ScenarioKeyRow r)
        {
            this.productId = r.getProductId();
            this.operationSeq = r.getOperationSeq();
            this.equipmentCode = r.getEquipmentCode();
        }
    }

    private EsopDashboardQueryDTO prepare(EsopDashboardQueryDTO query)
    {
        EsopDashboardQueryDTO q = query == null ? new EsopDashboardQueryDTO() : query;
        q.setAsOf(LocalDateTime.now());
        if (q.getOverdueHours() == null || q.getOverdueHours() <= 0)
        {
            q.setOverdueHours(DEFAULT_OVERDUE_HOURS);
        }
        return q;
    }

    private static List<String> unsupportedFilterNotes(EsopDashboardQueryDTO q)
    {
        List<String> notes = new ArrayList<>();
        if (q.getProductSeriesId() != null)
        {
            notes.add("productSeriesId 一期无落值载体（规则表系列列预留恒 ANY，执行/匹配表无系列列），筛选未生效");
        }
        if (q.getOperationCode() != null && !q.getOperationCode().isBlank())
        {
            notes.add("operationCode 一期无映射载体（工序锚点=seq+文本 F1-4），请改用 operationSeq，筛选未生效");
        }
        if (q.getSopCategory() != null && !q.getSopCategory().isBlank())
        {
            notes.add("sopCategory 分类主档在 SOP 侧、本模块统计列无载体，筛选未生效");
        }
        return notes;
    }

    /** 率值（百分数两位小数）；分母≤0 返回 null（空窗不判 0%，BI02 缺执行不当正常） */
    private static BigDecimal pct(long numerator, long denominator)
    {
        if (denominator <= 0L)
        {
            return null;
        }
        return BigDecimal.valueOf(numerator).multiply(HUNDRED)
                .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP);
    }

    private static String normDim(String dimValue)
    {
        return dimValue == null || dimValue.isBlank() ? "*" : dimValue.trim();
    }

    private static String blankToStar(String value, String prefix)
    {
        return value == null || value.isBlank() ? "*" : prefix + value.trim();
    }

    /** 原因文本归一（复发分组用）：去首尾空白，null→"*"；一期以精确文本等值为同类（语义归并无载体） */
    private static String normText(String value)
    {
        return value == null || value.isBlank() ? "*" : "R" + value.trim();
    }

    private static long nvl(Long value)
    {
        return value == null ? 0L : value;
    }

    private static <T> List<T> nz(List<T> list)
    {
        return list == null ? List.of() : list;
    }
}
