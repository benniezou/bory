package com.bory.mes.production.service.impl;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import com.bory.common.esop.port.SopContentQueryPort;
import com.bory.common.esop.port.SopStepView;
import com.bory.common.esop.port.SopVersionView;
import com.bory.mes.production.domain.dto.EsopDashboardQueryDTO;
import com.bory.mes.production.domain.dto.EsopDashboardRows.CoverageRuleRow;
import com.bory.mes.production.domain.dto.EsopDashboardRows.DimExecRow;
import com.bory.mes.production.domain.dto.EsopDashboardRows.DimStepReqRow;
import com.bory.mes.production.domain.dto.EsopDashboardRows.ExecStatusCountRow;
import com.bory.mes.production.domain.dto.EsopDashboardRows.IssueEventRow;
import com.bory.mes.production.domain.dto.EsopDashboardRows.IssueSummaryRow;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * FE-08 追溯看板统计守卫（纯 Mockito，不连库）：
 * BI04 ABORTED 不计完成、BI03 TEST 排除（XML 静态闸）、R_s 快照口径、
 * R_c/R_m 同屏与端口缺席降级、team 维度 UNSUPPORTED 不发 SQL、
 * 复发两步序（同幂等键两行只计一次 + 六要素两组各两行计复发 2 组）、
 * coverage 不出正式口径（CONFIGURED_SCENARIOS_ONLY）、NOT_APPLICABLE 不产出。
 */
class EsopDashboardGuardTest
{
    private static final LocalDateTime AS_OF = LocalDateTime.of(2026, 12, 28, 12, 0, 0);

    private MesEsopDashboardMapper mapper;
    private ObjectProvider<SopContentQueryPort> portProvider;
    private SopContentQueryPort port;
    private EsopDashboardServiceImpl service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp()
    {
        mapper = mock(MesEsopDashboardMapper.class);
        portProvider = mock(ObjectProvider.class);
        port = mock(SopContentQueryPort.class);
        service = new EsopDashboardServiceImpl(mapper, portProvider);
    }

    // ------------------------------------------------------------------
    // summary
    // ------------------------------------------------------------------

    @Test
    void summaryAbortedsCountInDenominatorNotNumerator()
    {
        when(mapper.selectExecStatusCounts(any())).thenReturn(List.of(
                statusRow("COMPLETED", 8L), statusRow("ABORTED", 2L), statusRow("IN_PROGRESS", 1L)));
        when(mapper.countExceptionExecutions(any())).thenReturn(3L);
        when(mapper.selectRequiredStepStats(any())).thenReturn(requiredRow(10L, 7L));
        when(mapper.countUnclosedIssues(any())).thenReturn(5L);
        stubCoverageEmpty();

        EsopDashboardSummaryVO vo = service.summary(new EsopDashboardQueryDTO());

        assertEquals(11L, vo.getExecutionCount());
        assertEquals(new BigDecimal("72.73"), vo.getCompletionRate()); // 8/11，ABORTED 不分子（BI04）
        assertEquals(new BigDecimal("27.27"), vo.getExceptionRate()); // 3/11
        assertEquals(new BigDecimal("70.00"), vo.getRequiredStepCompletionRate()); // 7/10 快照分母
        assertEquals(5L, vo.getUnclosedIssueCount());
        assertNotNull(vo.getAsOfTime());
        assertNotNull(vo.getStatAxisNote());
        assertTrue(vo.getStatAxisNote().contains("start_time"), "BI01 时间轴须明示");
        assertTrue(vo.getCaliberNote().contains("ABORTED"));
    }

    @Test
    void summaryNeverReturnsFormalCoverageOnlyConfiguredCaliber()
    {
        stubExecCountsEmpty();
        stubCoverageEmpty();
        EsopDashboardSummaryVO vo = service.summary(new EsopDashboardQueryDTO());

        // J01/FE-G69：不出正式覆盖率字段，只有已配场景口径 + 局限声明
        assertEquals("CONFIGURED_SCENARIOS_ONLY", vo.getCoverageCaliber());
        assertNotNull(vo.getCoverageLimitationNote());
        assertTrue(vo.getCoverageLimitationNote().contains("应覆盖清单"));
        assertNull(vo.getConfiguredScenarioCoverage()); // 分母 0 → null，不判 0%
    }

    // ------------------------------------------------------------------
    // BI03 XML 静态闸（照 EAM-07 U03 先例：读 classpath mapper XML 断言谓词存在）
    // ------------------------------------------------------------------

    @Test
    void dashboardMapperXmlExcludesTestModeAndTouchesOnlyMesTables() throws IOException
    {
        String xml = readMapperXml();
        assertTrue(xml.contains("match_mode"), "BI03：XML 必须含 match_mode 排除谓词");
        assertTrue(xml.contains("'TEST'"), "BI03：必须显式排除 TEST");
        assertTrue(xml.contains("e.start_time"), "BI01：执行时间轴=start_time");
        assertTrue(Pattern.compile("\\b(from|join)\\s+sop_").matcher(xml).find() == false,
                "模块边界：统计 SQL 不得直接 JOIN sop_ 表（跨域走端口）");
        assertTrue(xml.contains("required_flag = 1"), "BI05：R_s 分母取快照 required_flag");
        assertTrue(xml.contains("VERSION_CONFLICT"), "J07：CONFLICT 取 match_item 落库行");
    }

    // ------------------------------------------------------------------
    // execution metrics
    // ------------------------------------------------------------------

    @Test
    void teamDimensionUnsupportedAndNoSqlIssued()
    {
        EsopDashboardQueryDTO q = new EsopDashboardQueryDTO();
        q.setDimension("team");
        EsopExecutionMetricsVO vo = service.executionMetrics(q);

        assertFalse(vo.getDimensionSupported());
        assertTrue(vo.getDimensionUnsupportedReason().contains("FE-G74"));
        verify(mapper, never()).selectDimExecStats(any());
        verify(mapper, never()).selectSafetyStepAgg(any());
    }

    @Test
    void rcAndRmAlwaysTogetherWhenPortAvailable()
    {
        when(mapper.selectDimExecStats(any())).thenReturn(List.of(dimExec("77", 10L, 9L, 2L)));
        when(mapper.selectDimRequiredStepStats(any())).thenReturn(List.of(dimStepReq("77", 20L, 15L)));
        // 版本 500：step 11 安全关键、step 12 非安全
        when(portProvider.getIfAvailable()).thenReturn(port);
        when(port.findVersion(500L)).thenReturn(versionWithSafety(500L, 11L));
        when(mapper.selectSafetyStepAgg(any())).thenReturn(List.of(
                safetyRow("77", 500L, 11L, 6L, 2L, 1L),   // 安全关键：执行6 异常2 未执行1
                safetyRow("77", 500L, 12L, 4L, 3L, 0L))); // 非安全：不得进入 R_c/R_m

        EsopDashboardQueryDTO q = new EsopDashboardQueryDTO();
        q.setDimension("sopVersion"); // BI05：按执行记录冻结版本归属
        EsopExecutionMetricsVO vo = service.executionMetrics(q);

        assertTrue(vo.getMustShowTogether());
        assertEquals(1, vo.getRows().size());
        EsopExecutionMetricsVO.MetricRow row = vo.getRows().get(0);
        assertEquals(new BigDecimal("75.00"), row.getRequiredStepCompletionRate()); // 15/20
        assertEquals(new BigDecimal("20.00"), row.getExceptionRate()); // 2/10
        // R_c = 2/6、R_m = 1/(6+1)——同屏同时返回，仅安全关键 step 11 计入
        assertEquals(6L, row.getSafetyExecutedSteps());
        assertEquals(2L, row.getSafetyAbnormalSteps());
        assertEquals(1L, row.getSafetyNotExecutedSteps());
        assertEquals(7L, row.getSafetyPlannedSteps());
        assertEquals(new BigDecimal("33.33"), row.getSafetyCriticalAbnormalRate());
        assertEquals(new BigDecimal("14.29"), row.getSafetyCriticalMissRate());
        assertNotNull(row.getSafetyCriticalAbnormalRate());
        assertNotNull(row.getSafetyCriticalMissRate());
    }

    @Test
    void portAbsentDegradesRcRmToNullWithNote()
    {
        when(mapper.selectDimExecStats(any())).thenReturn(List.of(dimExec("77", 10L, 9L, 2L)));
        when(mapper.selectDimRequiredStepStats(any())).thenReturn(List.of(dimStepReq("77", 20L, 15L)));
        when(portProvider.getIfAvailable()).thenReturn(null);

        EsopDashboardQueryDTO q = new EsopDashboardQueryDTO();
        q.setDimension("product");
        EsopExecutionMetricsVO vo = service.executionMetrics(q);

        assertTrue(vo.getMustShowTogether());
        EsopExecutionMetricsVO.MetricRow row = vo.getRows().get(0);
        assertNull(row.getSafetyCriticalAbnormalRate());
        assertNull(row.getSafetyCriticalMissRate());
        assertFalse(row.getSafetyJudgable());
        verify(mapper, never()).selectSafetyStepAgg(any()); // 端口缺席连聚合都不发
        assertTrue(vo.getNotes().stream().anyMatch(n -> n.contains("R_c") && n.contains("R_m")));
    }

    // ------------------------------------------------------------------
    // 复发两步序（J05/FE-G73）
    // ------------------------------------------------------------------

    @Test
    void recurrenceTwoStepsDedupByIdempotentKeyThenSixFactorGroups()
    {
        when(mapper.selectIssueSummary(any())).thenReturn(issueSummary());
        when(mapper.selectIssueTypeCounts(any())).thenReturn(List.of());
        when(portProvider.getIfAvailable()).thenReturn(port);
        // 事件行（create_time asc）：
        // ①② 同幂等键 (step=100, MISSING_STEP) 两行 → 第一步去重后只剩 1 事件
        // ③④ 六要素组 A（P1/O2/E1/M1/参数类原因 rA）两事件（不同步骤）→ 复发
        // ⑤⑥ 六要素组 B（P1/O2/E2/M1/CONTENT_ERROR/rB）两事件 → 复发
        // 合计：去重后事件 5，复发组 2
        when(mapper.selectIssueEvents(any())).thenReturn(List.of(
                event(1L, 100L, "MISSING_STEP", "rA", 1L, 2, "E1", 1L),
                event(2L, 100L, "MISSING_STEP", "rA", 1L, 2, "E1", 1L),
                event(3L, 101L, "MISSING_STEP", "rA", 1L, 2, "E1", 1L),
                event(4L, 102L, "MISSING_STEP", "rA", 1L, 2, "E1", 1L),
                event(5L, 200L, "CONTENT_ERROR", "rB", 1L, 2, "E2", 1L),
                event(6L, 201L, "CONTENT_ERROR", "rB", 1L, 2, "E2", 1L)));

        EsopIssueMetricsVO vo = service.issueMetrics(new EsopDashboardQueryDTO());

        assertEquals(2L, vo.getRecurrenceCount());
        assertEquals(4L, vo.getSeriousCount());
        assertEquals(7L, vo.getIssueTotal());
        assertNotNull(vo.getDedupCaliberNote());
        assertTrue(vo.getDedupCaliberNote().contains("execution_step_id"));
        assertTrue(vo.getRecurrenceCaliberNote().contains("六要素"));
        // 恢复次数无事件载体 → null + 声明（FE-G49）
        assertNull(vo.getResumeCount());
        assertNotNull(vo.getResumeCaliberNote());
        assertEquals(2L, vo.getPendingResumeCount());
        assertEquals(72L, vo.getOverdueHoursUsed());
        assertNotNull(vo.getAvgHandleHours());
        assertNotNull(vo.getHandleDurationDistribution());
        assertEquals(3L, vo.getHandleDurationDistribution().getBucket0To4h());
    }

    @Test
    void dedupAndRecurrenceMethodsAreSeparateSteps()
    {
        List<IssueEventRow> raw = List.of(
                event(1L, 100L, "MISSING_STEP", "rA", 1L, 2, "E1", 1L),
                event(2L, 100L, "MISSING_STEP", "rA", 1L, 2, "E1", 1L));
        List<IssueEventRow> deduped = service.dedupByIssueIdempotentKey(raw);
        assertEquals(1, deduped.size(), "同幂等键两行第一步只计一次");
        // 第二步：去重后仅 1 事件，六要素组内不 >1 → 不是复发（两步不合并的边界）
        assertEquals(0L, service.countRecurrencesBySixFactors(deduped));
        // 无步骤挂接的单：每单自成一事件（键退化为 issueId）
        List<IssueEventRow> noStep = List.of(
                event(3L, null, "UNCLEAR", null, null, null, null, null),
                event(4L, null, "UNCLEAR", null, null, null, null, null));
        assertEquals(2, service.dedupByIssueIdempotentKey(noStep).size());
    }

    // ------------------------------------------------------------------
    // trend
    // ------------------------------------------------------------------

    @Test
    void trendPassesThroughDaysWithAxisNote()
    {
        TrendDayRow d = new TrendDayRow();
        d.setStatDate(LocalDate.of(2026, 12, 27));
        d.setExecutionCount(9L);
        d.setCompletedCount(8L);
        d.setExceptionCount(1L);
        when(mapper.selectDailyTrend(any())).thenReturn(List.of(d));

        EsopDashboardQueryDTO q = new EsopDashboardQueryDTO();
        q.setDateFrom(LocalDate.of(2026, 12, 1));
        q.setDateTo(LocalDate.of(2026, 12, 27));
        EsopExecutionTrendVO vo = service.executionTrend(q);

        assertEquals(1, vo.getDays().size());
        assertEquals(9L, vo.getDays().get(0).getExecutionCount());
        assertTrue(vo.getStatAxisNote().contains("start_time"), "BI01 时间轴须明示");
    }

    // ------------------------------------------------------------------
    // coverage
    // ------------------------------------------------------------------

    @Test
    void coverageStatusesAndNoNotApplicableAndPaging()
    {
        when(portProvider.getIfAvailable()).thenReturn(port);
        // 场景①P1/O1/E1：规则绑版本 500，EFFECTIVE 且在区间 → COVERED
        CoverageRuleRow r1 = rule(1L, 1, "E1", 900L, 500L);
        // 场景②P2/O1/E2：规则绑版本 600，SUSPENDED → INVALID（J06 只看状态区间）
        CoverageRuleRow r2 = rule(2L, 1, "E2", 901L, 600L);
        when(mapper.selectCoverageActiveRules(any())).thenReturn(List.of(r1, r2));
        // 场景③P3/O1/E3：有正式执行无规则 → NOT_COVERED
        when(mapper.selectExecutedScenarios(any())).thenReturn(List.of(key(3L, 1, "E3")));
        // 场景①同时命中冲突 → CONFLICT 优先
        when(mapper.selectConflictScenarios(any())).thenReturn(List.of(key(1L, 1, "E1")));
        when(port.findVersion(500L)).thenReturn(effectiveVersion(500L));
        when(port.findVersion(600L)).thenReturn(suspendedVersion(600L));

        EsopDashboardQueryDTO q = new EsopDashboardQueryDTO();
        q.setPageNum(1);
        q.setPageSize(10);
        EsopCoverageGapVO vo = service.coverageGaps(q);

        assertEquals(3L, vo.getTotal());
        // CONFLICT 优先于 COVERED（J07）；INVALID 只看版本状态与区间（J06）；NOT_COVERED=执行无规则
        assertEquals("CONFLICT", statusOf(vo, 1L, 1, "E1"));
        assertEquals("INVALID", statusOf(vo, 2L, 1, "E2"));
        assertEquals("NOT_COVERED", statusOf(vo, 3L, 1, "E3"));
        assertTrue(vo.getRows().stream().noneMatch(
                r -> "NOT_APPLICABLE".equals(r.getCoverageStatus())), "J08：一期不产出 NOT_APPLICABLE");
        assertTrue(vo.getNotApplicableNote().contains("J08"));
        assertTrue(vo.getCaliberNote().contains("FE-G78"));
    }

    @Test
    void coveragePortAbsentNeverFabricatesStatus()
    {
        when(portProvider.getIfAvailable()).thenReturn(null);
        CoverageRuleRow r1 = rule(1L, 1, "E1", 900L, 500L);
        when(mapper.selectCoverageActiveRules(any())).thenReturn(List.of(r1));
        when(mapper.selectExecutedScenarios(any())).thenReturn(List.of());
        when(mapper.selectConflictScenarios(any())).thenReturn(List.of());

        EsopCoverageGapVO vo = service.coverageGaps(new EsopDashboardQueryDTO());

        assertEquals(1L, vo.getTotal());
        assertNull(vo.getRows().get(0).getCoverageStatus(), "端口缺席不臆算覆盖状态");
        assertFalse(vo.getNotes().isEmpty());
    }

    // ------------------------------------------------------------------
    // 行构造小件
    // ------------------------------------------------------------------

    private void stubExecCountsEmpty()
    {
        when(mapper.selectExecStatusCounts(any())).thenReturn(List.of());
        when(mapper.countExceptionExecutions(any())).thenReturn(0L);
        when(mapper.selectRequiredStepStats(any())).thenReturn(requiredRow(0L, 0L));
        when(mapper.countUnclosedIssues(any())).thenReturn(0L);
    }

    private void stubCoverageEmpty()
    {
        when(portProvider.getIfAvailable()).thenReturn(port);
        when(mapper.selectCoverageActiveRules(any())).thenReturn(List.of());
        when(mapper.selectExecutedScenarios(any())).thenReturn(List.of());
        when(mapper.selectConflictScenarios(any())).thenReturn(List.of());
    }

    private static String readMapperXml() throws IOException
    {
        try (InputStream in = EsopDashboardGuardTest.class.getClassLoader()
                .getResourceAsStream("mapper/production/MesEsopDashboardMapper.xml"))
        {
            assertNotNull(in, "MesEsopDashboardMapper.xml 必须在 classpath（bory-mes 资源目录）");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static ExecStatusCountRow statusRow(String code, Long cnt)
    {
        ExecStatusCountRow r = new ExecStatusCountRow();
        r.setStatusCode(code);
        r.setCnt(cnt);
        return r;
    }

    private static RequiredStepRow requiredRow(Long total, Long done)
    {
        RequiredStepRow r = new RequiredStepRow();
        r.setRequiredTotal(total);
        r.setRequiredDone(done);
        return r;
    }

    private static DimExecRow dimExec(String dim, Long exec, Long completed, Long exception)
    {
        DimExecRow r = new DimExecRow();
        r.setDimValue(dim);
        r.setExecCount(exec);
        r.setCompletedCount(completed);
        r.setExceptionCount(exception);
        return r;
    }

    private static DimStepReqRow dimStepReq(String dim, Long total, Long done)
    {
        DimStepReqRow r = new DimStepReqRow();
        r.setDimValue(dim);
        r.setRequiredTotal(total);
        r.setRequiredDone(done);
        return r;
    }

    private static SafetyStepAggRow safetyRow(String dim, Long versionId, Long stepId,
            Long executed, Long abnormal, Long notExecuted)
    {
        SafetyStepAggRow r = new SafetyStepAggRow();
        r.setDimValue(dim);
        r.setSopVersionId(versionId);
        r.setSopStepId(stepId);
        r.setExecutedCount(executed);
        r.setAbnormalCount(abnormal);
        r.setNotExecutedCount(notExecuted);
        return r;
    }

    private static IssueSummaryRow issueSummary()
    {
        IssueSummaryRow r = new IssueSummaryRow();
        r.setIssueTotal(7L);
        r.setSeriousCount(4L);
        r.setBlockCount(2L);
        r.setPendingResumeCount(2L);
        r.setOverdueUnclosedCount(1L);
        r.setHandledCount(3L);
        r.setTotalHandleSeconds(3L * 2 * 3600L); // 平均 2h
        r.setBucket0To4h(3L);
        r.setBucket4To24h(0L);
        r.setBucket1To3d(0L);
        r.setBucketOver3d(0L);
        return r;
    }

    private static IssueEventRow event(Long id, Long stepId, String type, String rootCause,
            Long productId, Integer opSeq, String equip, Long moldId)
    {
        IssueEventRow e = new IssueEventRow();
        e.setIssueId(id);
        e.setExecutionStepId(stepId);
        e.setIssueType(type);
        e.setRootCause(rootCause);
        e.setProductId(productId);
        e.setOperationSeq(opSeq);
        e.setEquipmentCode(equip);
        e.setMoldId(moldId);
        e.setCreateTime(AS_OF.minusDays(id));
        return e;
    }

    private static CoverageRuleRow rule(Long productId, Integer opSeq, String equip, Long sopId, Long versionId)
    {
        CoverageRuleRow r = new CoverageRuleRow();
        r.setProductId(productId);
        r.setOperationSeq(opSeq);
        r.setEquipmentCode(equip);
        r.setSopId(sopId);
        r.setSopVersionId(versionId);
        return r;
    }

    private static ScenarioKeyRow key(Long productId, Integer opSeq, String equip)
    {
        ScenarioKeyRow r = new ScenarioKeyRow();
        r.setProductId(productId);
        r.setOperationSeq(opSeq);
        r.setEquipmentCode(equip);
        return r;
    }

    private static SopVersionView versionBase(Long versionId, String status)
    {
        SopVersionView v = new SopVersionView();
        v.setVersionId(versionId);
        v.setVersionStatus(status);
        v.setEffectiveTime(AS_OF.minusDays(30));
        v.setExpireTime(AS_OF.plusDays(30));
        return v;
    }

    private static SopVersionView effectiveVersion(Long versionId)
    {
        return versionBase(versionId, "EFFECTIVE");
    }

    private static SopVersionView suspendedVersion(Long versionId)
    {
        return versionBase(versionId, "SUSPENDED");
    }

    /** 版本视图：stepId 为安全关键，另含一个非安全必需步骤 */
    private static SopVersionView versionWithSafety(Long versionId, Long safetyStepId)
    {
        SopVersionView v = versionBase(versionId, "EFFECTIVE");
        SopStepView s1 = new SopStepView();
        s1.setStepId(safetyStepId);
        s1.setSafetyCriticalFlag(1);
        SopStepView s2 = new SopStepView();
        s2.setStepId(safetyStepId + 1);
        s2.setSafetyCriticalFlag(0);
        v.setSteps(List.of(s1, s2));
        return v;
    }

    private static String statusOf(EsopCoverageGapVO vo, Long productId, Integer opSeq, String equip)
    {
        return vo.getRows().stream()
                .filter(r -> productId.equals(r.getProductId())
                        && opSeq.equals(r.getOperationSeq())
                        && equip.equals(r.getEquipmentCode()))
                .findFirst()
                .map(EsopCoverageGapVO.GapRow::getCoverageStatus)
                .orElse("<missing>");
    }
}
